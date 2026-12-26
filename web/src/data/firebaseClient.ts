import { initializeApp, type FirebaseApp } from 'firebase/app';
import {
  browserLocalPersistence,
  getAuth,
  getRedirectResult,
  GoogleAuthProvider,
  onAuthStateChanged,
  setPersistence,
  signInWithPopup,
  signInWithRedirect,
  signOut,
  type Auth,
  type User,
} from 'firebase/auth';
import {
  addDoc,
  collection,
  doc,
  getDoc,
  getDocs,
  getFirestore,
  limit,
  onSnapshot,
  orderBy,
  query,
  serverTimestamp,
  setDoc,
  updateDoc,
  where,
  type Firestore,
  type Unsubscribe,
} from 'firebase/firestore';
import { createInitialBoard, getMaterialScore } from '../game/rulesEngine';
import { GAME_MODE_META, type GameMode, type GameState, rankTierForRating, toCompactString } from '../game/models';
import { calculateEloDelta } from '../game/elo';
import {
  buildCreateUserProfilePayload,
  buildLeaderboardPayload,
  buildMatchHistoryPayload,
  buildSettingsUpdatePayload,
  computeSeasonPointsGain,
  mapDocToLeaderboardEntry,
  mapDocToMatchHistory,
  mapDocToUserProfile,
  sanitizeDisplayName,
  sanitizePhotoUrl,
} from './accountMapping';
import type {
  BracketMatchDoc,
  LeaderboardEntry,
  MatchHistoryEntry,
  MatchRoom,
  TournamentDoc,
  UserProfile,
} from './types';

export interface FirebaseBundle {
  app: FirebaseApp;
  auth: Auth;
  db: Firestore;
  databaseId: string;
}

const DEFAULT_DATABASE_ID = 'ai-studio-android-royalema-544f1477-5f51-492f-9956-590490c12122';

let cachedBundle: FirebaseBundle | null | undefined = undefined;
let persistenceReady = false;

export function getMissingFirebaseEnvKeys(): string[] {
  const missing: string[] = [];
  if (!import.meta.env.VITE_FIREBASE_API_KEY) missing.push('VITE_FIREBASE_API_KEY');
  if (!import.meta.env.VITE_FIREBASE_PROJECT_ID) missing.push('VITE_FIREBASE_PROJECT_ID');
  if (!import.meta.env.VITE_FIREBASE_APP_ID) missing.push('VITE_FIREBASE_APP_ID');
  return missing;
}

export function getFirebaseBundle(): FirebaseBundle | null {
  if (cachedBundle !== undefined) return cachedBundle;
  const apiKey = import.meta.env.VITE_FIREBASE_API_KEY;
  const authDomain = import.meta.env.VITE_FIREBASE_AUTH_DOMAIN;
  const projectId = import.meta.env.VITE_FIREBASE_PROJECT_ID;
  const appId = import.meta.env.VITE_FIREBASE_APP_ID;
  const databaseId = import.meta.env.VITE_FIRESTORE_DATABASE_ID || DEFAULT_DATABASE_ID;

  if (!apiKey || !projectId || !appId) {
    cachedBundle = null;
    return null;
  }

  try {
    const app = initializeApp({
      apiKey,
      authDomain: authDomain || `${projectId}.firebaseapp.com`,
      projectId,
      storageBucket: import.meta.env.VITE_FIREBASE_STORAGE_BUCKET || '',
      messagingSenderId: import.meta.env.VITE_FIREBASE_MESSAGING_SENDER_ID || '',
      appId,
    });
    const auth = getAuth(app);
    if (!persistenceReady) {
      persistenceReady = true;
      setPersistence(auth, browserLocalPersistence).catch(() => {
        // Fallback silently if browser blocks localStorage persistence (e.g. strict private browsing).
      });
    }
    const db = getFirestore(app, databaseId);
    cachedBundle = { app, auth, db, databaseId };
  } catch {
    cachedBundle = null;
  }
  return cachedBundle;
}

export function isCloudConfigured(): boolean {
  return getFirebaseBundle() !== null;
}

export function subscribeAuth(cb: (user: User | null) => void): Unsubscribe {
  const fb = getFirebaseBundle();
  if (!fb) {
    cb(null);
    return () => {};
  }
  return onAuthStateChanged(fb.auth, cb);
}

/** Completes any pending redirect-based Google Sign-In (mobile Chrome fallback). */
export async function completeGoogleRedirectSignIn(): Promise<User | null> {
  const fb = getFirebaseBundle();
  if (!fb) return null;
  const res = await getRedirectResult(fb.auth);
  return res?.user ?? null;
}

/**
 * Signs in with Google using the exact same Firebase project and GoogleAuthProvider
 * as the Android app (matching uid across Android & Web with zero duplicate accounts).
 * Automatically falls back to redirect flow when mobile browsers block popups.
 */
export async function signInWithGoogleWeb(): Promise<User | null> {
  const fb = getFirebaseBundle();
  if (!fb) {
    throw new Error(
      `Firebase Web config is missing (${getMissingFirebaseEnvKeys().join(', ')}). Add those environment variables and redeploy.`
    );
  }
  const provider = new GoogleAuthProvider();
  provider.setCustomParameters({ prompt: 'select_account' });
  try {
    const res = await signInWithPopup(fb.auth, provider);
    return res.user;
  } catch (err: unknown) {
    const code = (err as { code?: string })?.code ?? '';
    if (code === 'auth/popup-blocked' || code === 'auth/operation-not-supported-in-this-browser') {
      await signInWithRedirect(fb.auth, provider);
      return null;
    }
    if (code === 'auth/popup-closed-by-user' || code === 'auth/cancelled-popup-request') {
      return null;
    }
    if (code === 'auth/unauthorized-domain') {
      throw new Error(
        `This domain (${window.location.hostname}) is not authorized in Firebase Auth. Add it under Authentication → Settings → Authorized domains.`
      );
    }
    throw err instanceof Error ? err : new Error('Google Sign-In failed.');
  }
}

export async function signOutWeb(): Promise<void> {
  const fb = getFirebaseBundle();
  if (!fb) return;
  await signOut(fb.auth);
}

/**
 * Reads users/{uid} FIRST so existing Android players NEVER get overwritten by web defaults.
 * Creates the profile ONLY if no document exists yet, matching RoyalemateRepository.ensureUserProfileExists.
 */
export async function ensureCloudUserProfile(user: User): Promise<UserProfile> {
  const fb = getFirebaseBundle();
  if (!fb) throw new Error('Firebase is not configured.');
  const uid = user.uid;
  const userRef = doc(fb.db, 'users', uid);
  const snap = await getDoc(userRef);

  if (snap.exists()) {
    const existing = mapDocToUserProfile(snap.id, snap.data() as Record<string, unknown>);
    const safeGooglePhoto = sanitizePhotoUrl(user.photoURL);
    // Only backfill photoUrl if the existing profile doesn't have one yet.
    if (!existing.photoUrl && safeGooglePhoto) {
      await updateDoc(userRef, {
        photoUrl: safeGooglePhoto,
        updatedAt: serverTimestamp(),
      });
      existing.photoUrl = safeGooglePhoto;
    }
    await syncCloudLeaderboard(existing);
    return existing;
  }

  const createPayload = buildCreateUserProfilePayload({
    userId: uid,
    displayName: user.displayName,
    email: user.email,
    photoUrl: user.photoURL,
  });
  await setDoc(userRef, {
    ...createPayload,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  const created = mapDocToUserProfile(uid, createPayload);
  await syncCloudLeaderboard(created);
  return created;
}

export function subscribeCloudProfile(
  uid: string,
  cb: (profile: UserProfile | null) => void,
  onErr?: (msg: string) => void
): Unsubscribe {
  const fb = getFirebaseBundle();
  if (!fb) {
    cb(null);
    return () => {};
  }
  return onSnapshot(
    doc(fb.db, 'users', uid),
    (snap) => {
      if (!snap.exists()) {
        cb(null);
        return;
      }
      cb(mapDocToUserProfile(snap.id, snap.data() as Record<string, unknown>));
    },
    (err) => onErr?.(err.message)
  );
}

/** Updates ONLY displayName + updatedAt on users/{uid} and leaderboard/{uid}. */
export async function updateCloudDisplayName(uid: string, newName: string): Promise<string> {
  const fb = getFirebaseBundle();
  if (!fb) throw new Error('Firebase is not configured.');
  const safeName = sanitizeDisplayName(newName);
  await updateDoc(doc(fb.db, 'users', uid), {
    displayName: safeName,
    updatedAt: serverTimestamp(),
  });
  try {
    await updateDoc(doc(fb.db, 'leaderboard', uid), {
      displayName: safeName,
      updatedAt: serverTimestamp(),
    });
  } catch {
    // Non-fatal if leaderboard doc doesn't exist yet; next sync creates it.
  }
  return safeName;
}

/** Updates ONLY allowed settings fields on users/{uid} per firestore.rules. */
export async function updateCloudSettings(uid: string, patch: Partial<UserProfile>): Promise<void> {
  const fb = getFirebaseBundle();
  if (!fb) return;
  const updates = buildSettingsUpdatePayload(patch);
  if (Object.keys(updates).length === 0) return;
  await updateDoc(doc(fb.db, 'users', uid), {
    ...updates,
    updatedAt: serverTimestamp(),
  });
}

export async function syncCloudLeaderboard(profile: UserProfile): Promise<void> {
  const fb = getFirebaseBundle();
  if (!fb || !profile.userId) return;
  const payload = buildLeaderboardPayload(profile);
  await setDoc(
    doc(fb.db, 'leaderboard', profile.userId),
    {
      ...payload,
      updatedAt: serverTimestamp(),
    }
  );
}

/** Reads users/{uid}/match_history ordered by playedAt desc (exact Android subcollection). */
export function subscribeCloudHistory(
  uid: string,
  cb: (entries: MatchHistoryEntry[]) => void,
  onErr?: (msg: string) => void
): Unsubscribe {
  const fb = getFirebaseBundle();
  if (!fb) {
    cb([]);
    return () => {};
  }
  const q = query(
    collection(fb.db, 'users', uid, 'match_history'),
    orderBy('playedAt', 'desc'),
    limit(50)
  );
  return onSnapshot(
    q,
    (snap) => {
      cb(snap.docs.map((d) => mapDocToMatchHistory(d.id, uid, d.data() as Record<string, unknown>)));
    },
    (err) => onErr?.(err.message)
  );
}

/**
 * Records a completed match to users/{uid}/match_history, updates users/{uid}
 * stats/rating/tier/seasonPoints, and syncs leaderboard/{uid}, matching Android RoyalemateRepository.
 */
export async function recordCloudMatchResult(
  profile: UserProfile,
  payload: {
    opponentName: string;
    opponentId: string | null;
    opponentRating: number;
    mode: GameMode;
    result: 'WIN' | 'LOSS' | 'DRAW';
    endReason: string;
    playerScore: number;
    opponentScore: number;
    turns: number;
    durationSeconds: number;
  }
): Promise<{ ratingDelta: number; nextProfile: UserProfile }> {
  const fb = getFirebaseBundle();
  if (!fb) throw new Error('Firebase is not configured.');
  const uid = fb.auth.currentUser?.uid;
  if (!uid || uid !== profile.userId) {
    throw new Error('User must be signed in before recording cloud match results.');
  }

  const modeMeta = GAME_MODE_META[payload.mode];
  const score = payload.result === 'WIN' ? 1 : payload.result === 'DRAW' ? 0.5 : 0;
  const ratingDelta = modeMeta.isRanked
    ? Math.max(-100, Math.min(100, calculateEloDelta(profile.rating, payload.opponentRating, score)))
    : 0;
  const seasonGain = computeSeasonPointsGain(payload.result, modeMeta.isRanked, modeMeta.isOnline);

  const histData = buildMatchHistoryPayload({
    userId: uid,
    opponentName: payload.opponentName,
    opponentId: payload.opponentId,
    mode: payload.mode,
    result: payload.result,
    endReason: payload.endReason,
    playerScore: payload.playerScore,
    opponentScore: payload.opponentScore,
    turns: payload.turns,
    durationSeconds: payload.durationSeconds,
    ratingDelta,
  });

  await addDoc(collection(fb.db, 'users', uid, 'match_history'), {
    ...histData,
    playedAt: serverTimestamp(),
  });

  const newRating = Math.max(0, Math.min(4000, profile.rating + ratingDelta));
  const newTier = rankTierForRating(newRating).id;
  const newWins = profile.wins + (payload.result === 'WIN' ? 1 : 0);
  const newLosses = profile.losses + (payload.result === 'LOSS' ? 1 : 0);
  const newDraws = profile.draws + (payload.result === 'DRAW' ? 1 : 0);
  const newSeasonPoints = profile.seasonPoints + seasonGain;

  await updateDoc(doc(fb.db, 'users', uid), {
    rating: newRating,
    tier: newTier,
    wins: newWins,
    losses: newLosses,
    draws: newDraws,
    seasonPoints: newSeasonPoints,
    updatedAt: serverTimestamp(),
  });

  const nextProfile: UserProfile = {
    ...profile,
    rating: newRating,
    tier: newTier,
    wins: newWins,
    losses: newLosses,
    draws: newDraws,
    seasonPoints: newSeasonPoints,
  };
  await syncCloudLeaderboard(nextProfile);
  return { ratingDelta, nextProfile };
}

function generateRoomCode(): string {
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  let code = '';
  for (let i = 0; i < 6; i++) {
    code += chars[Math.floor(Math.random() * chars.length)];
  }
  return code;
}

export function subscribeWaitingRooms(cb: (rooms: MatchRoom[]) => void, onErr: (msg: string) => void): Unsubscribe {
  const fb = getFirebaseBundle();
  if (!fb) {
    cb([]);
    return () => {};
  }
  const q = query(collection(fb.db, 'match_rooms'), where('status', '==', 'WAITING'), limit(25));
  return onSnapshot(
    q,
    (snap) => {
      cb(snap.docs.map((d) => ({ id: d.id, ...(d.data() as Omit<MatchRoom, 'id'>) })));
    },
    (err) => onErr(err.message)
  );
}

/** Reads singular `leaderboard` collection (exact Android collection name). */
export function subscribeLeaderboard(cb: (entries: LeaderboardEntry[]) => void, onErr: (msg: string) => void): Unsubscribe {
  const fb = getFirebaseBundle();
  if (!fb) {
    cb([]);
    return () => {};
  }
  const q = query(collection(fb.db, 'leaderboard'), orderBy('rating', 'desc'), limit(50));
  return onSnapshot(
    q,
    (snap) => {
      cb(snap.docs.map((d) => mapDocToLeaderboardEntry(d.id, d.data() as Record<string, unknown>)));
    },
    (err) => onErr(err.message)
  );
}

export async function createCloudRoom(mode: string, profile: UserProfile, tournamentId?: string | null): Promise<MatchRoom> {
  const fb = getFirebaseBundle();
  if (!fb) throw new Error('Cloud multiplayer is not configured.');
  const roomCode = generateRoomCode();
  const initialCompact = toCompactString(createInitialBoard());
  const payload: Record<string, unknown> = {
    roomCode,
    mode,
    status: 'WAITING',
    whiteUserId: profile.userId,
    whiteDisplayName: sanitizeDisplayName(profile.displayName),
    whiteRating: Math.max(0, Math.min(4000, Math.trunc(profile.rating))),
    blackUserId: '',
    blackDisplayName: '',
    blackRating: 0,
    memberUids: [profile.userId],
    boardCompact: initialCompact,
    turn: 'WHITE',
    whiteLiquidity: 5,
    blackLiquidity: 5,
    remainingSeconds: 900,
    sequenceNumber: 0,
    lastMoveNotation: '',
    lastActionBy: profile.userId,
    winnerColor: 'NONE',
    endReason: 'NONE',
    whiteScore: 3,
    blackScore: 3,
  };
  if (tournamentId && tournamentId.trim()) {
    payload.tournamentId = tournamentId.trim().slice(0, 128);
  }
  const ref = await addDoc(collection(fb.db, 'match_rooms'), {
    ...payload,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  return { id: ref.id, ...(payload as Omit<MatchRoom, 'id'>) };
}

export async function joinCloudRoomByCode(code: string, profile: UserProfile): Promise<MatchRoom> {
  const fb = getFirebaseBundle();
  if (!fb) throw new Error('Cloud multiplayer is not configured.');
  const q = query(
    collection(fb.db, 'match_rooms'),
    where('roomCode', '==', code.toUpperCase()),
    where('status', '==', 'WAITING'),
    limit(1)
  );
  const snap = await getDocs(q);
  if (snap.empty) throw new Error(`No open room found for code ${code.toUpperCase()}.`);
  const d = snap.docs[0];
  const room = { id: d.id, ...(d.data() as Omit<MatchRoom, 'id'>) };
  if (room.whiteUserId === profile.userId) return room;
  return joinExistingCloudRoom(room, profile);
}

export async function joinExistingCloudRoom(room: MatchRoom, profile: UserProfile): Promise<MatchRoom> {
  const fb = getFirebaseBundle();
  if (!fb) throw new Error('Cloud multiplayer is not configured.');
  const updated = {
    status: 'ACTIVE' as const,
    blackUserId: profile.userId,
    blackDisplayName: sanitizeDisplayName(profile.displayName),
    blackRating: Math.max(0, Math.min(4000, Math.trunc(profile.rating))),
    memberUids: [room.whiteUserId, profile.userId],
    updatedAt: serverTimestamp(),
  };
  await updateDoc(doc(fb.db, 'match_rooms', room.id), updated);
  return {
    ...room,
    status: 'ACTIVE',
    blackUserId: profile.userId,
    blackDisplayName: sanitizeDisplayName(profile.displayName),
    blackRating: Math.max(0, Math.min(4000, Math.trunc(profile.rating))),
    memberUids: [room.whiteUserId, profile.userId],
  };
}

export async function cancelCloudRoom(roomId: string): Promise<void> {
  const fb = getFirebaseBundle();
  if (!fb) return;
  await updateDoc(doc(fb.db, 'match_rooms', roomId), { status: 'CANCELLED', updatedAt: serverTimestamp() });
}

export function subscribeRoom(roomId: string, cb: (room: MatchRoom | null) => void): Unsubscribe {
  const fb = getFirebaseBundle();
  if (!fb) return () => {};
  return onSnapshot(doc(fb.db, 'match_rooms', roomId), (snap) => {
    if (!snap.exists()) {
      cb(null);
      return;
    }
    cb({ id: snap.id, ...(snap.data() as Omit<MatchRoom, 'id'>) });
  });
}

export async function commitCloudMove(room: MatchRoom, actorUid: string, next: GameState): Promise<void> {
  const fb = getFirebaseBundle();
  if (!fb) return;
  await updateDoc(doc(fb.db, 'match_rooms', room.id), {
    boardCompact: toCompactString(next.board),
    turn: next.turn,
    whiteLiquidity: Math.max(0, Math.min(10, next.whiteLiquidity)),
    blackLiquidity: Math.max(0, Math.min(10, next.blackLiquidity)),
    remainingSeconds: Math.max(0, Math.min(900, Math.trunc(next.remainingSeconds))),
    sequenceNumber: next.sequenceNumber,
    lastMoveNotation: next.lastNotation.slice(0, 40),
    lastActionBy: actorUid,
    winnerColor: next.winner,
    endReason: next.endReason,
    status: next.winner === 'NONE' ? 'ACTIVE' : 'FINISHED',
    whiteScore: Math.max(0, Math.min(200, getMaterialScore(next.board, 'WHITE'))),
    blackScore: Math.max(0, Math.min(200, getMaterialScore(next.board, 'BLACK'))),
    updatedAt: serverTimestamp(),
  });
}

export function subscribeTournaments(cb: (items: TournamentDoc[]) => void): Unsubscribe {
  const fb = getFirebaseBundle();
  if (!fb) {
    cb([]);
    return () => {};
  }
  const q = query(collection(fb.db, 'tournaments'), limit(25));
  return onSnapshot(q, (snap) => {
    cb(snap.docs.map((d) => ({ id: d.id, ...(d.data() as Omit<TournamentDoc, 'id'>) })));
  });
}

/** Reads tournaments/{tournamentId}/bracket_matches subcollection (exact Android path). */
export function subscribeBrackets(tournamentId: string, cb: (items: BracketMatchDoc[]) => void): Unsubscribe {
  const fb = getFirebaseBundle();
  if (!fb) {
    cb([]);
    return () => {};
  }
  const q = collection(fb.db, 'tournaments', tournamentId, 'bracket_matches');
  return onSnapshot(q, (snap) => {
    cb(
      snap.docs
        .map((d) => ({ id: d.id, ...(d.data() as Omit<BracketMatchDoc, 'id'>) }))
        .sort((a, b) => a.round - b.round || a.slot - b.slot)
    );
  });
}
