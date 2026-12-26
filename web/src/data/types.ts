import type { BoardThemeOption } from '../game/models';

export interface UserProfile {
  id: string;
  userId: string;
  displayName: string;
  photoUrl?: string | null;
  email?: string | null;
  rating: number;
  tier: string;
  wins: number;
  losses: number;
  draws: number;
  seasonPoints: number;
  soundEnabled: boolean;
  hapticsEnabled: boolean;
  boardTheme: BoardThemeOption;
  showHints: boolean;
  showCoordinates: boolean;
  autoFlipLocal: boolean;
}

export interface MatchHistoryEntry {
  id: string;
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
  playedAtMs: number;
}

export interface LeaderboardEntry {
  id: string;
  userId: string;
  displayName: string;
  photoUrl?: string | null;
  rating: number;
  tier: string;
  wins: number;
  losses: number;
  draws: number;
  seasonPoints: number;
}

export interface MatchRoom {
  id: string;
  roomCode: string;
  mode: string;
  status: 'WAITING' | 'ACTIVE' | 'FINISHED' | 'CANCELLED';
  whiteUserId: string;
  whiteDisplayName: string;
  whiteRating: number;
  blackUserId: string;
  blackDisplayName: string;
  blackRating: number;
  memberUids: string[];
  boardCompact: string;
  turn: 'WHITE' | 'BLACK';
  whiteLiquidity: number;
  blackLiquidity: number;
  remainingSeconds: number;
  sequenceNumber: number;
  lastMoveNotation: string;
  lastActionBy: string;
  winnerColor: 'NONE' | 'WHITE' | 'BLACK' | 'DRAW';
  endReason: string;
  whiteScore: number;
  blackScore: number;
  tournamentId?: string | null;
}

export interface TournamentDoc {
  id: string;
  name: string;
  creatorUid: string;
  status: 'REGISTRATION' | 'IN_PROGRESS' | 'COMPLETED';
  maxPlayers: number;
  participantUids: string[];
  participantNames: string[];
  entryMinRating: number;
  winnerUid?: string | null;
  winnerName?: string | null;
}

export interface BracketMatchDoc {
  id: string;
  tournamentId: string;
  round: number;
  slot: number;
  playerAUid: string;
  playerAName: string;
  playerBUid: string;
  playerBName: string;
  winnerUid: string;
  winnerName: string;
  status: string;
  roomId: string;
}
