export const RoyalemateConfig = {
  BOARD_SIZE: 8,
  STARTING_LIQUIDITY: 5,
  MAX_LIQUIDITY: 10,
  LIQUIDITY_GAIN_PER_TURN: 1,
  MAX_PURCHASES_PER_TURN: 1,
  MAX_ACTIVE_PIECES_PER_PLAYER: 16,
  MATCH_DURATION_SECONDS: 900, // 15 minutes shared timer
  INITIAL_RATING: 1200,
} as const;

export type PieceColor = 'WHITE' | 'BLACK';

export function oppositeColor(color: PieceColor): PieceColor {
  return color === 'WHITE' ? 'BLACK' : 'WHITE';
}

export function homeRankRow(color: PieceColor): number {
  return color === 'WHITE' ? 7 : 0;
}

export function pawnStartRow(color: PieceColor): number {
  return color === 'WHITE' ? 6 : 1;
}

export function promotionRow(color: PieceColor): number {
  return color === 'WHITE' ? 0 : 7;
}

export function pawnForwardDelta(color: PieceColor): number {
  return color === 'WHITE' ? -1 : 1;
}

export type PieceType = 'PAWN' | 'BISHOP' | 'ROOK' | 'KNIGHT' | 'QUEEN' | 'KING';

export interface PieceMeta {
  type: PieceType;
  cost: number | null;
  endgameValue: number;
  maxLimit: number;
  shortCode: string;
  displayName: string;
}

export const PIECE_META: Record<PieceType, PieceMeta> = {
  PAWN: { type: 'PAWN', cost: 1, endgameValue: 1, maxLimit: 8, shortCode: 'P', displayName: 'Pawn' },
  BISHOP: { type: 'BISHOP', cost: 3, endgameValue: 3, maxLimit: 4, shortCode: 'B', displayName: 'Bishop' },
  ROOK: { type: 'ROOK', cost: 4, endgameValue: 4, maxLimit: 4, shortCode: 'R', displayName: 'Rook' },
  KNIGHT: { type: 'KNIGHT', cost: 5, endgameValue: 5, maxLimit: 4, shortCode: 'N', displayName: 'Knight' },
  QUEEN: { type: 'QUEEN', cost: 7, endgameValue: 7, maxLimit: 4, shortCode: 'Q', displayName: 'Queen' },
  KING: { type: 'KING', cost: null, endgameValue: 0, maxLimit: 1, shortCode: 'K', displayName: 'King' },
};

export const PURCHASABLE_ORDER: PieceType[] = ['PAWN', 'BISHOP', 'ROOK', 'KNIGHT', 'QUEEN'];
export const PROMOTION_ORDER: PieceType[] = ['QUEEN', 'KNIGHT', 'ROOK', 'BISHOP'];
export const ALL_PIECE_TYPES: PieceType[] = ['PAWN', 'ROOK', 'KNIGHT', 'BISHOP', 'QUEEN', 'KING'];

export function getPieceImageUrl(type: PieceType, color: PieceColor): string {
  const prefix = color === 'WHITE' ? 'w' : 'b';
  return `/assets/pieces/${prefix}_${type.toLowerCase()}.png`;
}

export function preloadChessPieceAssets(): void {
  if (typeof Image === 'undefined') return;
  for (const color of ['WHITE', 'BLACK'] as const) {
    for (const type of ALL_PIECE_TYPES) {
      const img = new Image();
      img.src = getPieceImageUrl(type, color);
    }
  }
}

export interface Piece {
  type: PieceType;
  color: PieceColor;
}

export function pieceCompactChar(piece: Piece): string {
  const code = PIECE_META[piece.type].shortCode;
  return piece.color === 'WHITE' ? code.toUpperCase() : code.toLowerCase();
}

export function pieceFromCompactChar(c: string): Piece | null {
  switch (c) {
    case 'P': return { type: 'PAWN', color: 'WHITE' };
    case 'B': return { type: 'BISHOP', color: 'WHITE' };
    case 'R': return { type: 'ROOK', color: 'WHITE' };
    case 'N': return { type: 'KNIGHT', color: 'WHITE' };
    case 'Q': return { type: 'QUEEN', color: 'WHITE' };
    case 'K': return { type: 'KING', color: 'WHITE' };
    case 'p': return { type: 'PAWN', color: 'BLACK' };
    case 'b': return { type: 'BISHOP', color: 'BLACK' };
    case 'r': return { type: 'ROOK', color: 'BLACK' };
    case 'n': return { type: 'KNIGHT', color: 'BLACK' };
    case 'q': return { type: 'QUEEN', color: 'BLACK' };
    case 'k': return { type: 'KING', color: 'BLACK' };
    default: return null;
  }
}

export interface Square {
  row: number;
  col: number;
}

export function isInside(sq: Square): boolean {
  return sq.row >= 0 && sq.row <= 7 && sq.col >= 0 && sq.col <= 7;
}

export function sqIndex(sq: Square): number {
  return sq.row * 8 + sq.col;
}

export function sqFromIndex(index: number): Square {
  return { row: Math.floor(index / 8), col: index % 8 };
}

export function sqEqual(a: Square | null | undefined, b: Square | null | undefined): boolean {
  if (!a || !b) return false;
  return a.row === b.row && a.col === b.col;
}

export function toAlgebraic(sq: Square): string {
  return `${String.fromCharCode(97 + sq.col)}${8 - sq.row}`;
}

export function sqKey(sq: Square): string {
  return `${sq.row},${sq.col}`;
}

export type BoardState = (Piece | null)[]; // Always length 64

export function getPiece(board: BoardState, row: number, col: number): Piece | null {
  if (row < 0 || row > 7 || col < 0 || col > 7) return null;
  return board[row * 8 + col];
}

export function getPieceAt(board: BoardState, sq: Square): Piece | null {
  return getPiece(board, sq.row, sq.col);
}

export function withPiece(board: BoardState, sq: Square, piece: Piece | null): BoardState {
  const next = board.slice();
  next[sqIndex(sq)] = piece;
  return next;
}

export function movePiece(board: BoardState, from: Square, to: Square, promotedTo?: PieceType | null): BoardState {
  const moving = getPieceAt(board, from);
  if (!moving) return board;
  const next = board.slice();
  next[sqIndex(from)] = null;
  next[sqIndex(to)] = promotedTo ? { type: promotedTo, color: moving.color } : moving;
  return next;
}

export function findKing(board: BoardState, color: PieceColor): Square | null {
  for (let i = 0; i < 64; i++) {
    const p = board[i];
    if (p && p.type === 'KING' && p.color === color) return sqFromIndex(i);
  }
  return null;
}

export function toCompactString(board: BoardState): string {
  let s = '';
  for (let i = 0; i < 64; i++) {
    const p = board[i];
    s += p ? pieceCompactChar(p) : '.';
  }
  return s;
}

export function fromCompactString(compact: string): BoardState {
  if (compact.length !== 64) {
    throw new Error('Compact board string must have length 64');
  }
  const board: BoardState = new Array(64);
  for (let i = 0; i < 64; i++) {
    board[i] = pieceFromCompactChar(compact[i]);
  }
  return board;
}

export interface PurchasePlacement {
  type: PieceType;
  square: Square;
}

export interface MoveAction {
  from: Square;
  to: Square;
  promotion?: PieceType | null;
}

export interface TurnAction {
  purchase?: PurchasePlacement | null;
  move: MoveAction;
}

export type EndReason = 'NONE' | 'CHECKMATE' | 'TIMER_SCORE' | 'STALEMATE' | 'RESIGN';

export const END_REASON_LABELS: Record<EndReason, string> = {
  NONE: 'In Progress',
  CHECKMATE: 'Checkmate',
  TIMER_SCORE: 'Time Expired — Piece Value',
  STALEMATE: 'Stalemate Draw',
  RESIGN: 'Resignation',
};

export type MatchWinner = 'NONE' | 'WHITE' | 'BLACK' | 'DRAW';

export type AiDifficulty = 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED' | 'EXPERT';

export const AI_DIFFICULTY_META: Record<AiDifficulty, { label: string; subtitle: string; elo: number; botName: string }> = {
  BEGINNER: { label: 'Beginner', subtitle: 'Learns liquidity & basic trades', elo: 900, botName: 'Squire Bot (Beginner)' },
  INTERMEDIATE: { label: 'Intermediate', subtitle: 'Balances economy & tactics', elo: 1200, botName: 'Knight Bot (Intermediate)' },
  ADVANCED: { label: 'Advanced', subtitle: 'Deep search & tempo buys', elo: 1550, botName: 'Bishop Bot (Advanced)' },
  EXPERT: { label: 'Expert', subtitle: 'Grandmaster precision & traps', elo: 1950, botName: 'Monarch Bot (Expert)' },
};

export type GameMode =
  | 'AI_BEGINNER'
  | 'AI_INTERMEDIATE'
  | 'AI_ADVANCED'
  | 'AI_EXPERT'
  | 'LOCAL'
  | 'PVP_QUICK'
  | 'PVP_PRIVATE'
  | 'RANKED'
  | 'TOURNAMENT';

export const GAME_MODE_META: Record<GameMode, { displayName: string; shortLabel: string; isOnline: boolean; isRanked: boolean; isAi: boolean; aiDifficulty?: AiDifficulty }> = {
  AI_BEGINNER: { displayName: 'AI · Beginner', shortLabel: 'Beginner', isOnline: false, isRanked: false, isAi: true, aiDifficulty: 'BEGINNER' },
  AI_INTERMEDIATE: { displayName: 'AI · Intermediate', shortLabel: 'Intermediate', isOnline: false, isRanked: false, isAi: true, aiDifficulty: 'INTERMEDIATE' },
  AI_ADVANCED: { displayName: 'AI · Advanced', shortLabel: 'Advanced', isOnline: false, isRanked: false, isAi: true, aiDifficulty: 'ADVANCED' },
  AI_EXPERT: { displayName: 'AI · Expert', shortLabel: 'Expert', isOnline: false, isRanked: false, isAi: true, aiDifficulty: 'EXPERT' },
  LOCAL: { displayName: 'Local Duel', shortLabel: 'Pass & Play', isOnline: false, isRanked: false, isAi: false },
  PVP_QUICK: { displayName: 'Quick Match', shortLabel: 'Online PvP', isOnline: true, isRanked: false, isAi: false },
  PVP_PRIVATE: { displayName: 'Private Room', shortLabel: 'Invite Friend', isOnline: true, isRanked: false, isAi: false },
  RANKED: { displayName: 'Ranked Arena', shortLabel: 'Ranked Elo', isOnline: true, isRanked: true, isAi: false },
  TOURNAMENT: { displayName: 'Tournament', shortLabel: 'Cup Match', isOnline: true, isRanked: true, isAi: false },
};

export interface MoveRecord {
  sequenceNumber: number;
  color: PieceColor;
  notation: string;
  purchasedType?: PieceType | null;
  capturedType?: PieceType | null;
  resultingCheck: boolean;
  resultingCheckmate: boolean;
}

export interface GameState {
  board: BoardState;
  turn: PieceColor;
  whiteLiquidity: number;
  blackLiquidity: number;
  remainingSeconds: number;
  sequenceNumber: number;
  winner: MatchWinner;
  endReason: EndReason;
  inCheckColor: PieceColor | null;
  lastMoveFrom: Square | null;
  lastMoveTo: Square | null;
  lastPurchasedSquare: Square | null;
  lastNotation: string;
  moveHistory: MoveRecord[];
}

export function liquidityOf(state: GameState, color: PieceColor): number {
  return color === 'WHITE' ? state.whiteLiquidity : state.blackLiquidity;
}

export function withLiquidity(state: GameState, color: PieceColor, value: number): GameState {
  const clamped = Math.max(0, Math.min(RoyalemateConfig.MAX_LIQUIDITY, value));
  return color === 'WHITE'
    ? { ...state, whiteLiquidity: clamped }
    : { ...state, blackLiquidity: clamped };
}

export function isFinished(state: GameState): boolean {
  return state.winner !== 'NONE';
}

export type ActionOutcome =
  | { accepted: true; newState: GameState; record: MoveRecord }
  | { accepted: false; reason: string; violationCode: string };

export type SecurityViolationLevel = 'CLEAN' | 'WARNING' | 'RESTRICTED' | 'UNDER_REVIEW';

export const SECURITY_LEVEL_LABELS: Record<SecurityViolationLevel, string> = {
  CLEAN: 'Verified',
  WARNING: 'Caution',
  RESTRICTED: 'Cooldown Active',
  UNDER_REVIEW: 'Flagged for Review',
};

export interface SecurityEvent {
  sequenceNumber: number;
  actionSummary: string;
  valid: boolean;
  detail: string;
  timestampMillis: number;
}

export interface RankTierInfo {
  id: 'PAWN' | 'KNIGHT' | 'BISHOP' | 'ROOK' | 'QUEEN' | 'GRAND_MONARCH';
  displayName: string;
  minRating: number;
}

export const RANK_TIERS: RankTierInfo[] = [
  { id: 'PAWN', displayName: 'Pawn', minRating: 0 },
  { id: 'KNIGHT', displayName: 'Knight', minRating: 1050 },
  { id: 'BISHOP', displayName: 'Bishop', minRating: 1250 },
  { id: 'ROOK', displayName: 'Rook', minRating: 1450 },
  { id: 'QUEEN', displayName: 'Queen', minRating: 1700 },
  { id: 'GRAND_MONARCH', displayName: 'Grand Monarch', minRating: 2000 },
];

export function rankTierForRating(rating: number): RankTierInfo {
  let matched = RANK_TIERS[0];
  for (const tier of RANK_TIERS) {
    if (rating >= tier.minRating) matched = tier;
  }
  return matched;
}

export function rankTierPieceType(tierId: RankTierInfo['id']): PieceType {
  return tierId === 'GRAND_MONARCH' ? 'KING' : tierId;
}

export type BoardThemeOption = 'ROYAL_MIDNIGHT' | 'CLASSIC_WALNUT' | 'EMERALD_COURT';

export interface BoardPalette {
  id: BoardThemeOption;
  displayName: string;
  shortName: string;
  lightSquare: string;
  darkSquare: string;
  frameOuter: string;
  frameInner: string;
  labelColor: string;
}

export const BOARD_PALETTES: Record<BoardThemeOption, BoardPalette> = {
  ROYAL_MIDNIGHT: {
    id: 'ROYAL_MIDNIGHT',
    displayName: 'Royal Midnight',
    shortName: 'Royal',
    lightSquare: '#E8E1CF',
    darkSquare: '#273D70',
    frameOuter: '#0B1328',
    frameInner: '#E2B95F',
    labelColor: '#E2B95F',
  },
  CLASSIC_WALNUT: {
    id: 'CLASSIC_WALNUT',
    displayName: 'Classic Walnut',
    shortName: 'Classic',
    lightSquare: '#ECD6B0',
    darkSquare: '#6B4628',
    frameOuter: '#2C1B0E',
    frameInner: '#D6AC58',
    labelColor: '#E6C88A',
  },
  EMERALD_COURT: {
    id: 'EMERALD_COURT',
    displayName: 'Emerald Court',
    shortName: 'Emerald',
    lightSquare: '#E1E8DA',
    darkSquare: '#2B6753',
    frameOuter: '#0D261E',
    frameInner: '#D8B86A',
    labelColor: '#E2D098',
  },
};
