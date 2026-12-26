import { rankTierForRating, RoyalemateConfig } from '../game/models';
import type { BracketMatchDoc, MatchHistoryEntry, TournamentDoc, UserProfile } from './types';

const KEYS = {
  PROFILE: 'royalemate_profile_v2',
  HISTORY: 'royalemate_history_v2',
  TOURNAMENTS: 'royalemate_tournaments_v2',
  BRACKETS: 'royalemate_brackets_v2',
} as const;

export function createDefaultProfile(overrides?: Partial<UserProfile>): UserProfile {
  const uid = overrides?.userId || `guest_${Math.random().toString(36).slice(2, 10)}`;
  const rating = overrides?.rating ?? RoyalemateConfig.INITIAL_RATING;
  return {
    id: uid,
    userId: uid,
    displayName: overrides?.displayName || 'Royal Player',
    photoUrl: overrides?.photoUrl ?? null,
    email: overrides?.email ?? null,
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
    ...overrides,
  };
}

export function loadLocalProfile(): UserProfile {
  try {
    const raw = localStorage.getItem(KEYS.PROFILE);
    if (raw) {
      const parsed = JSON.parse(raw) as Partial<UserProfile>;
      return createDefaultProfile(parsed);
    }
  } catch {
    // ignore
  }
  const fresh = createDefaultProfile();
  saveLocalProfile(fresh);
  return fresh;
}

export function saveLocalProfile(profile: UserProfile): void {
  try {
    localStorage.setItem(KEYS.PROFILE, JSON.stringify(profile));
  } catch {
    // ignore
  }
}

export function loadLocalHistory(): MatchHistoryEntry[] {
  try {
    const raw = localStorage.getItem(KEYS.HISTORY);
    if (raw) return JSON.parse(raw) as MatchHistoryEntry[];
  } catch {
    // ignore
  }
  return [];
}

export function saveLocalHistory(entries: MatchHistoryEntry[]): void {
  try {
    localStorage.setItem(KEYS.HISTORY, JSON.stringify(entries.slice(0, 60)));
  } catch {
    // ignore
  }
}

export function loadLocalTournaments(): TournamentDoc[] {
  try {
    const raw = localStorage.getItem(KEYS.TOURNAMENTS);
    if (raw) return JSON.parse(raw) as TournamentDoc[];
  } catch {
    // ignore
  }
  return [];
}

export function saveLocalTournaments(items: TournamentDoc[]): void {
  try {
    localStorage.setItem(KEYS.TOURNAMENTS, JSON.stringify(items));
  } catch {
    // ignore
  }
}

export function loadLocalBrackets(): Record<string, BracketMatchDoc[]> {
  try {
    const raw = localStorage.getItem(KEYS.BRACKETS);
    if (raw) return JSON.parse(raw) as Record<string, BracketMatchDoc[]>;
  } catch {
    // ignore
  }
  return {};
}

export function saveLocalBrackets(map: Record<string, BracketMatchDoc[]>): void {
  try {
    localStorage.setItem(KEYS.BRACKETS, JSON.stringify(map));
  } catch {
    // ignore
  }
}
