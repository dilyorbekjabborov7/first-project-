import { type BoardThemeOption, rankTierForRating, RoyalemateConfig } from '../game/models.ts';
import type { LeaderboardEntry, MatchHistoryEntry, UserProfile } from './types.ts';

const VALID_BOARD_THEMES: ReadonlySet<string> = new Set([
  'ROYAL_MIDNIGHT',
  'CLASSIC_WALNUT',
  'EMERALD_COURT',
]);

export const VALID_MATCH_MODES: ReadonlySet<string> = new Set([
  'AI_BEGINNER',
  'AI_INTERMEDIATE',
  'AI_ADVANCED',
  'AI_EXPERT',
  'LOCAL',
  'PVP_QUICK',
  'PVP_PRIVATE',
  'RANKED',
  'TOURNAMENT',
]);

const VALID_END_REASONS: ReadonlySet<string> = new Set([
  'CHECKMATE',
  'TIMER_SCORE',
  'STALEMATE',
  'RESIGN',
]);

/** Matches RoyalemateRepository.sanitizeDisplayName (2..30 chars). */
export function sanitizeDisplayName(raw: string | null | undefined): string {
  const cleaned = (raw ?? '').trim().replace(/\s+/g, ' ').slice(0, 30);
  return cleaned.length >= 2 ? cleaned : 'Royal Player';
}

/** Allow only https:// URLs for user avatars (max 500 chars per firestore.rules). */
export function sanitizePhotoUrl(raw: string | null | undefined): string | undefined {
  const trimmed = (raw ?? '').trim();
  if (!trimmed || trimmed.length > 500) return undefined;
  try {
    const parsed = new URL(trimmed);
    return parsed.protocol === 'https:' ? trimmed : undefined;
  } catch {
    return undefined;
  }
}

export function sanitizeEmail(raw: string | null | undefined): string | undefined {
  const trimmed = (raw ?? '').trim();
  if (!trimmed || trimmed.length > 200) return undefined;
  return trimmed;
}

export function sanitizeBoardTheme(raw: unknown): BoardThemeOption {
  return typeof raw === 'string' && VALID_BOARD_THEMES.has(raw)
    ? (raw as BoardThemeOption)
    : 'ROYAL_MIDNIGHT';
}

function clampInt(value: unknown, min: number, max: number, fallback: number): number {
  const n = typeof value === 'number' && Number.isFinite(value) ? Math.trunc(value) : fallback;
  return Math.max(min, Math.min(max, n));
}

export function computeSeasonPointsGain(
  result: 'WIN' | 'LOSS' | 'DRAW',
  isRanked: boolean,
  isOnline: boolean
): number {
  if (result === 'WIN') return isRanked ? 30 : isOnline ? 18 : 8;
  if (result === 'DRAW') return 5;
  return 2;
}

/** Builds a firestore.rules-compliant payload for creating users/{uid} (no null optionals). */
export function buildCreateUserProfilePayload(params: {
  userId: string;
  displayName?: string | null;
  email?: string | null;
  photoUrl?: string | null;
}): Record<string, unknown> {
  const safeName = sanitizeDisplayName(params.displayName);
  const safePhoto = sanitizePhotoUrl(params.photoUrl);
  const safeEmail = sanitizeEmail(params.email);
  const rating = RoyalemateConfig.INITIAL_RATING;
  const payload: Record<string, unknown> = {
    userId: params.userId,
    displayName: safeName,
    rating,
    tier: rankTierForRating(rating).id,
    wins: 0,
    losses: 0,
    draws: 0,
    seasonPoints: 0,
    soundEnabled: true,
    hapticsEnabled: true,
    boardTheme: 'ROYAL_MIDNIGHT',
    showHints: true,
    showCoordinates: true,
    autoFlipLocal: true,
  };
  if (safePhoto) payload.photoUrl = safePhoto;
  if (safeEmail) payload.email = safeEmail;
  return payload;
}

/** Maps a Firestore users/{uid} document to UserProfile matching Android FirestoreModels.kt. */
export function mapDocToUserProfile(docId: string, data: Record<string, unknown>): UserProfile {
  const rating = clampInt(data.rating, 0, 4000, RoyalemateConfig.INITIAL_RATING);
  const tier =
    typeof data.tier === 'string' && data.tier.length > 0
      ? data.tier
      : rankTierForRating(rating).id;
  return {
    id: docId,
    userId: typeof data.userId === 'string' && data.userId ? data.userId : docId,
    displayName: sanitizeDisplayName(typeof data.displayName === 'string' ? data.displayName : 'Royal Player'),
    photoUrl: sanitizePhotoUrl(typeof data.photoUrl === 'string' ? data.photoUrl : null) ?? null,
    email: sanitizeEmail(typeof data.email === 'string' ? data.email : null) ?? null,
    rating,
    tier,
    wins: clampInt(data.wins, 0, 1_000_000, 0),
    losses: clampInt(data.losses, 0, 1_000_000, 0),
    draws: clampInt(data.draws, 0, 1_000_000, 0),
    seasonPoints: clampInt(data.seasonPoints, 0, 10_000_000, 0),
    soundEnabled: typeof data.soundEnabled === 'boolean' ? data.soundEnabled : true,
    hapticsEnabled: typeof data.hapticsEnabled === 'boolean' ? data.hapticsEnabled : true,
    boardTheme: sanitizeBoardTheme(data.boardTheme),
    showHints: typeof data.showHints === 'boolean' ? data.showHints : true,
    showCoordinates: typeof data.showCoordinates === 'boolean' ? data.showCoordinates : true,
    autoFlipLocal: typeof data.autoFlipLocal === 'boolean' ? data.autoFlipLocal : true,
  };
}

/** Builds a firestore.rules-compliant non-PII payload for leaderboard/{uid} (never includes email). */
export function buildLeaderboardPayload(profile: UserProfile): Record<string, unknown> {
  const rating = clampInt(profile.rating, 0, 4000, RoyalemateConfig.INITIAL_RATING);
  const safePhoto = sanitizePhotoUrl(profile.photoUrl);
  const payload: Record<string, unknown> = {
    userId: profile.userId,
    displayName: sanitizeDisplayName(profile.displayName),
    rating,
    tier: rankTierForRating(rating).id,
    wins: clampInt(profile.wins, 0, 1_000_000, 0),
    losses: clampInt(profile.losses, 0, 1_000_000, 0),
    draws: clampInt(profile.draws, 0, 1_000_000, 0),
    seasonPoints: clampInt(profile.seasonPoints, 0, 10_000_000, 0),
  };
  if (safePhoto) payload.photoUrl = safePhoto;
  return payload;
}

/** Builds a firestore.rules-compliant payload for users/{uid}/match_history/{matchId}. */
export function buildMatchHistoryPayload(params: {
  userId: string;
  opponentName: string;
  opponentId?: string | null;
  mode: string;
  result: 'WIN' | 'LOSS' | 'DRAW';
  endReason: string;
  playerScore: number;
  opponentScore: number;
  turns: number;
  durationSeconds: number;
  ratingDelta: number;
}): Record<string, unknown> {
  const cleanOpponentName = (params.opponentName || 'Opponent').trim().slice(0, 40) || 'Opponent';
  const cleanMode = VALID_MATCH_MODES.has(params.mode) ? params.mode : 'AI_INTERMEDIATE';
  const cleanEndReason = VALID_END_REASONS.has(params.endReason) ? params.endReason : 'RESIGN';
  const payload: Record<string, unknown> = {
    userId: params.userId,
    opponentName: cleanOpponentName,
    mode: cleanMode,
    result: params.result,
    endReason: cleanEndReason,
    playerScore: clampInt(params.playerScore, 0, 200, 0),
    opponentScore: clampInt(params.opponentScore, 0, 200, 0),
    turns: clampInt(params.turns, 0, 2000, 0),
    durationSeconds: clampInt(params.durationSeconds, 0, 900, 0),
    ratingDelta: clampInt(params.ratingDelta, -100, 100, 0),
  };
  const oppId = (params.opponentId ?? '').trim().slice(0, 128);
  if (oppId) payload.opponentId = oppId;
  return payload;
}

/** Maps a Firestore leaderboard/{uid} doc safely. */
export function mapDocToLeaderboardEntry(docId: string, data: Record<string, unknown>): LeaderboardEntry {
  const rating = clampInt(data.rating, 0, 4000, RoyalemateConfig.INITIAL_RATING);
  return {
    id: docId,
    userId: typeof data.userId === 'string' && data.userId ? data.userId : docId,
    displayName: sanitizeDisplayName(typeof data.displayName === 'string' ? data.displayName : 'Royal Player'),
    photoUrl: sanitizePhotoUrl(typeof data.photoUrl === 'string' ? data.photoUrl : null) ?? null,
    rating,
    tier:
      typeof data.tier === 'string' && data.tier.length > 0
        ? data.tier
        : rankTierForRating(rating).id,
    wins: clampInt(data.wins, 0, 1_000_000, 0),
    losses: clampInt(data.losses, 0, 1_000_000, 0),
    draws: clampInt(data.draws, 0, 1_000_000, 0),
    seasonPoints: clampInt(data.seasonPoints, 0, 10_000_000, 0),
  };
}

/** Maps a Firestore users/{uid}/match_history/{matchId} doc safely. */
export function mapDocToMatchHistory(
  docId: string,
  fallbackUid: string,
  data: Record<string, unknown>
): MatchHistoryEntry {
  const ts = data.playedAt as { toMillis?: () => number } | undefined;
  return {
    id: docId,
    userId: typeof data.userId === 'string' && data.userId ? data.userId : fallbackUid,
    opponentName: typeof data.opponentName === 'string' && data.opponentName ? data.opponentName : 'Opponent',
    opponentId: typeof data.opponentId === 'string' ? data.opponentId : null,
    mode: typeof data.mode === 'string' ? data.mode : 'AI_INTERMEDIATE',
    result:
      data.result === 'WIN' || data.result === 'LOSS' || data.result === 'DRAW'
        ? data.result
        : 'DRAW',
    endReason: typeof data.endReason === 'string' ? data.endReason : 'CHECKMATE',
    playerScore: clampInt(data.playerScore, 0, 200, 0),
    opponentScore: clampInt(data.opponentScore, 0, 200, 0),
    turns: clampInt(data.turns, 0, 2000, 0),
    durationSeconds: clampInt(data.durationSeconds, 0, 900, 0),
    ratingDelta: clampInt(data.ratingDelta, -100, 100, 0),
    playedAtMs: ts?.toMillis ? ts.toMillis() : Date.now(),
  };
}

/** Extracts ONLY allowed settings fields for users/{uid} updates per firestore.rules. */
export function buildSettingsUpdatePayload(patch: Partial<UserProfile>): Record<string, unknown> {
  const out: Record<string, unknown> = {};
  if (typeof patch.soundEnabled === 'boolean') out.soundEnabled = patch.soundEnabled;
  if (typeof patch.hapticsEnabled === 'boolean') out.hapticsEnabled = patch.hapticsEnabled;
  if (patch.boardTheme !== undefined) out.boardTheme = sanitizeBoardTheme(patch.boardTheme);
  if (typeof patch.showHints === 'boolean') out.showHints = patch.showHints;
  if (typeof patch.showCoordinates === 'boolean') out.showCoordinates = patch.showCoordinates;
  if (typeof patch.autoFlipLocal === 'boolean') out.autoFlipLocal = patch.autoFlipLocal;
  return out;
}
