import { initializeApp, type FirebaseApp } from 'firebase/app';
import {
  getAuth,
  GoogleAuthProvider,
  onAuthStateChanged,
  signInWithPopup,
  signOut,
  type Auth,
  type User,
} from 'firebase/auth';
import {
  addDoc,
  collection,
  doc,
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
import { createInitialBoard } from '../game/rulesEngine';
import { type GameState, rankTierForRating, toCompactString } from '../game/models';
import { getMaterialScore } from '../game/rulesEngine';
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

let cachedBundle: FirebaseBundle | null | undefined = undefined;

export function getFirebaseBundle(): FirebaseBundle | null {
  if (cachedBundle !== undefined) return cachedBundle;
  const apiKey = import.meta.env.VITE_FIREBASE_API_KEY;
  const authDomain = import.meta.env.VITE_FIREBASE_AUTH_DOMAIN;
  const projectId = import.meta.env.VITE_FIREBASE_PROJECT_ID;
  const appId = import.meta.env.VITE_FIREBASE_APP_ID;
  const databaseId =
    import.meta.env.VITE_FIRESTORE_DATABASE_ID ||
    'ai-studio-android-royalema-544f1477-5f51-492f-9956-590490c12122';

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

export async function signInWithGoogleWeb(): Promise<User | null> {
  const fb = getFirebaseBundle();
  if (!fb) throw new Error('Cloud multiplayer is not configured on this deployment.');
  const provider = new GoogleAuthProvider();
  const res = await signInWithPopup(fb.auth, provider);
  return res.user;
}

export async function signOutWeb(): Promise<void> {
  const fb = getFirebaseBundle();
  if (!fb) return;
  await signOut(fb.auth);
}

function generateRoomCode(): string {
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  let code = '';
  for (let i = 0; i < 6; i++) {
    code += chars[Math.floor(Math.random() * chars.length)];
  }
  return code;
}

export async function upsertCloudProfile(profile: UserProfile): Promise<void> {
  const fb = getFirebaseBundle();
  if (!fb) return;
  const userRef = doc(fb.db, 'users', profile.userId);
  await setDoc(
    userRef,
    {
      userId: profile.userId,
      displayName: profile.displayName,
      photoUrl: profile.photoUrl ?? null,
      email: profile.email ?? null,
      rating: profile.rating,
      tier: rankTierForRating(profile.rating).id,
      wins: profile.wins,
      losses: profile.losses,
      draws: profile.draws,
      seasonPoints: profile.seasonPoints,
      soundEnabled: profile.soundEnabled,
      hapticsEnabled: profile.hapticsEnabled,
      boardTheme: profile.boardTheme,
      showHints: profile.showHints,
      showCoordinates: profile.showCoordinates,
      autoFlipLocal: profile.autoFlipLocal,
      updatedAt: serverTimestamp(),
    },
    { merge: true }
  );

  const lbRef = doc(fb.db, 'leaderboards', profile.userId);
  await setDoc(
    lbRef,
    {
      userId: profile.userId,
      displayName: profile.displayName,
      photoUrl: profile.photoUrl ?? null,
      rating: profile.rating,
      tier: rankTierForRating(profile.rating).id,
      wins: profile.wins,
      losses: profile.losses,
      draws: profile.draws,
      seasonPoints: profile.seasonPoints,
      updatedAt: serverTimestamp(),
    },
    { merge: true }
  );
}

export function subscribeWaitingRooms(cb: (rooms: MatchRoom[]) => void, onErr: (msg: string) => void): Unsubscribe {
  const fb = getFirebaseBundle();
  if (!fb) {
    cb([]);
    return () => {};
  }
  const q = query(collection(fb.db, 'match_rooms'), where('status', '==', 'WAITING'), limit(20));
  return onSnapshot(
    q,
    (snap) => {
      const rooms = snap.docs.map((d) => ({ id: d.id, ...(d.data() as Omit<MatchRoom, 'id'>) }));
      cb(rooms);
    },
    (err) => onErr(err.message)
  );
}

export function subscribeLeaderboard(cb: (entries: LeaderboardEntry[]) => void, onErr: (msg: string) => void): Unsubscribe {
  const fb = getFirebaseBundle();
  if (!fb) {
    cb([]);
    return () => {};
  }
  const q = query(collection(fb.db, 'leaderboards'), orderBy('rating', 'desc'), limit(50));
  return onSnapshot(
    q,
    (snap) => {
      cb(snap.docs.map((d) => ({ id: d.id, ...(d.data() as Omit<LeaderboardEntry, 'id'>) })));
    },
    (err) => onErr(err.message)
  );
}

export function subscribeCloudHistory(uid: string, cb: (entries: MatchHistoryEntry[]) => void): Unsubscribe {
  const fb = getFirebaseBundle();
  if (!fb) {
    cb([]);
    return () => {};
  }
  const q = query(
    collection(fb.db, 'match_history'),
    where('userId', '==', uid),
    limit(40)
  );
  return onSnapshot(q, (snap) => {
    const list = snap.docs
      .map((d) => {
        const data = d.data() as Record<string, unknown>;
        const ts = data.playedAt as { toMillis?: () => number } | undefined;
        return {
          id: d.id,
          userId: String(data.userId ?? uid),
          opponentName: String(data.opponentName ?? 'Opponent'),
          opponentId: (data.opponentId as string | null) ?? null,
          mode: String(data.mode ?? 'QUICK'),
          result: (data.result as 'WIN' | 'LOSS' | 'DRAW') ?? 'DRAW',
          endReason: String(data.endReason ?? 'CHECKMATE'),
          playerScore: Number(data.playerScore ?? 0),
          opponentScore: Number(data.opponentScore ?? 0),
          turns: Number(data.turns ?? 0),
          durationSeconds: Number(data.durationSeconds ?? 0),
          ratingDelta: Number(data.ratingDelta ?? 0),
          playedAtMs: ts?.toMillis ? ts.toMillis() : Date.now(),
        };
      })
      .sort((a, b) => b.playedAtMs - a.playedAtMs);
    cb(list);
  });
}

export async function recordCloudMatchHistory(entry: Omit<MatchHistoryEntry, 'id' | 'playedAtMs'>): Promise<void> {
  const fb = getFirebaseBundle();
  if (!fb) return;
  await addDoc(collection(fb.db, 'match_history'), {
    ...entry,
    playedAt: serverTimestamp(),
  });
}

export async function createCloudRoom(mode: string, profile: UserProfile): Promise<MatchRoom> {
  const fb = getFirebaseBundle();
  if (!fb) throw new Error('Cloud multiplayer is not configured.');
  const roomCode = generateRoomCode();
  const initialCompact = toCompactString(createInitialBoard());
  const payload = {
    roomCode,
    mode,
    status: 'WAITING' as const,
    whiteUserId: profile.userId,
    whiteDisplayName: profile.displayName,
    whiteRating: profile.rating,
    blackUserId: '',
    blackDisplayName: '',
    blackRating: 0,
    memberUids: [profile.userId],
    boardCompact: initialCompact,
    turn: 'WHITE' as const,
    whiteLiquidity: 5,
    blackLiquidity: 5,
    remainingSeconds: 900,
    sequenceNumber: 0,
    lastMoveNotation: '',
    lastActionBy: profile.userId,
    winnerColor: 'NONE' as const,
    endReason: 'NONE',
    whiteScore: 3,
    blackScore: 3,
    tournamentId: null,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };
  const ref = await addDoc(collection(fb.db, 'match_rooms'), payload);
  return { id: ref.id, ...payload };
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
    blackDisplayName: profile.displayName,
    blackRating: profile.rating,
    memberUids: [room.whiteUserId, profile.userId],
    updatedAt: serverTimestamp(),
  };
  await updateDoc(doc(fb.db, 'match_rooms', room.id), updated);
  return { ...room, ...updated };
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
    whiteLiquidity: next.whiteLiquidity,
    blackLiquidity: next.blackLiquidity,
    remainingSeconds: next.remainingSeconds,
    sequenceNumber: next.sequenceNumber,
    lastMoveNotation: next.lastNotation,
    lastActionBy: actorUid,
    winnerColor: next.winner,
    endReason: next.endReason,
    status: next.winner === 'NONE' ? 'ACTIVE' : 'FINISHED',
    whiteScore: getMaterialScore(next.board, 'WHITE'),
    blackScore: getMaterialScore(next.board, 'BLACK'),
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

export function subscribeBrackets(tournamentId: string, cb: (items: BracketMatchDoc[]) => void): Unsubscribe {
  const fb = getFirebaseBundle();
  if (!fb) {
    cb([]);
    return () => {};
  }
  const q = query(collection(fb.db, 'brackets'), where('tournamentId', '==', tournamentId));
  return onSnapshot(q, (snap) => {
    cb(
      snap.docs
        .map((d) => ({ id: d.id, ...(d.data() as Omit<BracketMatchDoc, 'id'>) }))
        .sort((a, b) => a.round - b.round || a.slot - b.slot)
    );
  });
}
