import {
  type ActionOutcome,
  type BoardState,
  type EndReason,
  findKing,
  type GameState,
  getPiece,
  getPieceAt,
  homeRankRow,
  isFinished,
  isInside,
  liquidityOf,
  type MatchWinner,
  type MoveAction,
  type MoveRecord,
  movePiece,
  oppositeColor,
  pawnForwardDelta,
  pawnStartRow,
  type Piece,
  PIECE_META,
  type PieceColor,
  type PieceType,
  PROMOTION_ORDER,
  promotionRow,
  PURCHASABLE_ORDER,
  type PurchasePlacement,
  RoyalemateConfig,
  sqEqual,
  sqFromIndex,
  sqIndex,
  type Square,
  toAlgebraic,
  type TurnAction,
  withPiece,
} from './models.ts';

const KNIGHT_OFFSETS: readonly [number, number][] = [
  [-2, -1], [-2, 1], [-1, -2], [-1, 2],
  [1, -2], [1, 2], [2, -1], [2, 1],
];

const ORTHOGONAL_DIRS: readonly [number, number][] = [[-1, 0], [1, 0], [0, -1], [0, 1]];
const DIAGONAL_DIRS: readonly [number, number][] = [[-1, -1], [-1, 1], [1, -1], [1, 1]];

export function createInitialBoard(): BoardState {
  const squares: BoardState = new Array(64).fill(null);
  // Black: King e8 (0,4), Pawns d7,e7,f7 (1,3..5)
  squares[sqIndex({ row: 0, col: 4 })] = { type: 'KING', color: 'BLACK' };
  squares[sqIndex({ row: 1, col: 3 })] = { type: 'PAWN', color: 'BLACK' };
  squares[sqIndex({ row: 1, col: 4 })] = { type: 'PAWN', color: 'BLACK' };
  squares[sqIndex({ row: 1, col: 5 })] = { type: 'PAWN', color: 'BLACK' };

  // White: King e1 (7,4), Pawns d2,e2,f2 (6,3..5)
  squares[sqIndex({ row: 7, col: 4 })] = { type: 'KING', color: 'WHITE' };
  squares[sqIndex({ row: 6, col: 3 })] = { type: 'PAWN', color: 'WHITE' };
  squares[sqIndex({ row: 6, col: 4 })] = { type: 'PAWN', color: 'WHITE' };
  squares[sqIndex({ row: 6, col: 5 })] = { type: 'PAWN', color: 'WHITE' };
  return squares;
}

export function createInitialState(): GameState {
  return {
    board: createInitialBoard(),
    turn: 'WHITE',
    whiteLiquidity: RoyalemateConfig.STARTING_LIQUIDITY,
    blackLiquidity: RoyalemateConfig.STARTING_LIQUIDITY,
    remainingSeconds: RoyalemateConfig.MATCH_DURATION_SECONDS,
    sequenceNumber: 0,
    winner: 'NONE',
    endReason: 'NONE',
    inCheckColor: null,
    lastMoveFrom: null,
    lastMoveTo: null,
    lastPurchasedSquare: null,
    lastNotation: '',
    moveHistory: [],
  };
}

export function getActiveCount(board: BoardState, color: PieceColor, type: PieceType): number {
  let count = 0;
  for (let i = 0; i < 64; i++) {
    const p = board[i];
    if (p && p.color === color && p.type === type) count++;
  }
  return count;
}

export function getTotalActiveCount(board: BoardState, color: PieceColor): number {
  let count = 0;
  for (let i = 0; i < 64; i++) {
    const p = board[i];
    if (p && p.color === color) count++;
  }
  return count;
}

export function getMaterialScore(board: BoardState, color: PieceColor): number {
  let total = 0;
  for (let i = 0; i < 64; i++) {
    const p = board[i];
    if (p && p.color === color) total += PIECE_META[p.type].endgameValue;
  }
  return total;
}

export function getValidPlacementSquares(board: BoardState, color: PieceColor): Square[] {
  const rankRow = homeRankRow(color);
  const squares: Square[] = [];
  for (let col = 0; col < 8; col++) {
    const sq = { row: rankRow, col };
    if (getPieceAt(board, sq) === null) squares.push(sq);
  }
  return squares;
}

export function validatePurchase(
  state: GameState,
  color: PieceColor,
  type: PieceType,
  targetSquare: Square | null
): string | null {
  if (isFinished(state)) return 'Match is already finished.';
  const meta = PIECE_META[type];
  if (meta.cost === null) return `${meta.displayName} cannot be purchased.`;
  const balance = liquidityOf(state, color);
  if (balance < meta.cost) return `Need ${meta.cost} Liquidity (you have ${balance}).`;
  const totalActive = getTotalActiveCount(state.board, color);
  if (totalActive >= RoyalemateConfig.MAX_ACTIVE_PIECES_PER_PLAYER) {
    return `Maximum ${RoyalemateConfig.MAX_ACTIVE_PIECES_PER_PLAYER} active pieces reached.`;
  }
  const typeActive = getActiveCount(state.board, color, type);
  if (typeActive >= meta.maxLimit) {
    return `Maximum ${meta.maxLimit} ${meta.displayName}s already active.`;
  }
  const validSquares = getValidPlacementSquares(state.board, color);
  if (validSquares.length === 0) return 'No empty squares available on your first rank.';
  if (targetSquare) {
    if (!isInside(targetSquare)) return 'Placement square is outside the board.';
    if (targetSquare.row !== homeRankRow(color)) {
      return 'Purchased pieces must be placed on your own first rank.';
    }
    if (getPieceAt(state.board, targetSquare) !== null) {
      return `Placement square ${toAlgebraic(targetSquare)} is already occupied.`;
    }
  }
  return null;
}

export function canPurchasePiece(state: GameState, color: PieceColor, type: PieceType): boolean {
  return validatePurchase(state, color, type, null) === null;
}

export function getAvailablePromotionTypes(board: BoardState, color: PieceColor): PieceType[] {
  return PROMOTION_ORDER.filter((candidate) => getActiveCount(board, color, candidate) < PIECE_META[candidate].maxLimit);
}

export function isPromotionSquare(color: PieceColor, type: PieceType, to: Square): boolean {
  return type === 'PAWN' && to.row === promotionRow(color);
}

export function isSquareAttacked(board: BoardState, target: Square, byColor: PieceColor): boolean {
  // Pawn attacks
  const attackerPawnRow = target.row - pawnForwardDelta(byColor);
  if (attackerPawnRow >= 0 && attackerPawnRow <= 7) {
    for (const dc of [-1, 1]) {
      const p = getPiece(board, attackerPawnRow, target.col + dc);
      if (p && p.color === byColor && p.type === 'PAWN') return true;
    }
  }

  // Knight attacks
  for (const [dr, dc] of KNIGHT_OFFSETS) {
    const p = getPiece(board, target.row + dr, target.col + dc);
    if (p && p.color === byColor && p.type === 'KNIGHT') return true;
  }

  // King attacks
  for (let dr = -1; dr <= 1; dr++) {
    for (let dc = -1; dc <= 1; dc++) {
      if (dr === 0 && dc === 0) continue;
      const p = getPiece(board, target.row + dr, target.col + dc);
      if (p && p.color === byColor && p.type === 'KING') return true;
    }
  }

  // Orthogonal rays (Rook / Queen)
  for (const [dr, dc] of ORTHOGONAL_DIRS) {
    let r = target.row + dr;
    let c = target.col + dc;
    while (r >= 0 && r <= 7 && c >= 0 && c <= 7) {
      const p = getPiece(board, r, c);
      if (p) {
        if (p.color === byColor && (p.type === 'ROOK' || p.type === 'QUEEN')) return true;
        break;
      }
      r += dr;
      c += dc;
    }
  }

  // Diagonal rays (Bishop / Queen)
  for (const [dr, dc] of DIAGONAL_DIRS) {
    let r = target.row + dr;
    let c = target.col + dc;
    while (r >= 0 && r <= 7 && c >= 0 && c <= 7) {
      const p = getPiece(board, r, c);
      if (p) {
        if (p.color === byColor && (p.type === 'BISHOP' || p.type === 'QUEEN')) return true;
        break;
      }
      r += dr;
      c += dc;
    }
  }
  return false;
}

export function isKingInCheck(board: BoardState, color: PieceColor): boolean {
  const kingSq = findKing(board, color);
  if (!kingSq) return true;
  return isSquareAttacked(board, kingSq, oppositeColor(color));
}

function addRayTargets(
  board: BoardState,
  from: Square,
  color: PieceColor,
  dirs: readonly [number, number][],
  out: Square[]
): void {
  for (const [dr, dc] of dirs) {
    let r = from.row + dr;
    let c = from.col + dc;
    while (r >= 0 && r <= 7 && c >= 0 && c <= 7) {
      const sq = { row: r, col: c };
      const occupant = getPieceAt(board, sq);
      if (!occupant) {
        out.push(sq);
      } else {
        if (occupant.color !== color) out.push(sq);
        break;
      }
      r += dr;
      c += dc;
    }
  }
}

export function getPseudoLegalTargets(board: BoardState, from: Square): Square[] {
  const piece = getPieceAt(board, from);
  if (!piece) return [];
  const result: Square[] = [];
  const color = piece.color;

  switch (piece.type) {
    case 'PAWN': {
      const dir = pawnForwardDelta(color);
      const oneStep = { row: from.row + dir, col: from.col };
      if (isInside(oneStep) && getPieceAt(board, oneStep) === null) {
        result.push(oneStep);
        const twoStep = { row: from.row + 2 * dir, col: from.col };
        if (from.row === pawnStartRow(color) && isInside(twoStep) && getPieceAt(board, twoStep) === null) {
          result.push(twoStep);
        }
      }
      for (const dc of [-1, 1]) {
        const diag = { row: from.row + dir, col: from.col + dc };
        const target = getPieceAt(board, diag);
        if (isInside(diag) && target && target.color !== color) {
          result.push(diag);
        }
      }
      break;
    }
    case 'KNIGHT': {
      for (const [dr, dc] of KNIGHT_OFFSETS) {
        const sq = { row: from.row + dr, col: from.col + dc };
        if (isInside(sq)) {
          const occupant = getPieceAt(board, sq);
          if (!occupant || occupant.color !== color) result.push(sq);
        }
      }
      break;
    }
    case 'BISHOP':
      addRayTargets(board, from, color, DIAGONAL_DIRS, result);
      break;
    case 'ROOK':
      addRayTargets(board, from, color, ORTHOGONAL_DIRS, result);
      break;
    case 'QUEEN':
      addRayTargets(board, from, color, ORTHOGONAL_DIRS, result);
      addRayTargets(board, from, color, DIAGONAL_DIRS, result);
      break;
    case 'KING': {
      for (let dr = -1; dr <= 1; dr++) {
        for (let dc = -1; dc <= 1; dc++) {
          if (dr === 0 && dc === 0) continue;
          const sq = { row: from.row + dr, col: from.col + dc };
          if (isInside(sq)) {
            const occupant = getPieceAt(board, sq);
            if (!occupant || occupant.color !== color) result.push(sq);
          }
        }
      }
      break;
    }
  }
  return result;
}

export function getLegalTargetsFrom(board: BoardState, from: Square): Square[] {
  const piece = getPieceAt(board, from);
  if (!piece) return [];
  return getPseudoLegalTargets(board, from).filter((to) => {
    const nextBoard = movePiece(board, from, to);
    return !isKingInCheck(nextBoard, piece.color);
  });
}

export function getAllLegalMoves(board: BoardState, color: PieceColor): MoveAction[] {
  const moves: MoveAction[] = [];
  for (let idx = 0; idx < 64; idx++) {
    const piece = board[idx];
    if (!piece || piece.color !== color) continue;
    const from = sqFromIndex(idx);
    for (const to of getLegalTargetsFrom(board, from)) {
      if (isPromotionSquare(color, piece.type, to)) {
        const promos = getAvailablePromotionTypes(board, color);
        for (const promo of promos) {
          moves.push({ from, to, promotion: promo });
        }
      } else {
        moves.push({ from, to });
      }
    }
  }
  return moves;
}

export function hasAnyLegalTurnAction(state: GameState, color: PieceColor): boolean {
  if (getAllLegalMoves(state.board, color).length > 0) return true;
  const placementSquares = getValidPlacementSquares(state.board, color);
  if (placementSquares.length === 0) return false;
  const purchasable = PURCHASABLE_ORDER.filter((t) => canPurchasePiece(state, color, t));
  for (const type of purchasable) {
    for (const sq of placementSquares) {
      const placedBoard = withPiece(state.board, sq, { type, color });
      if (getAllLegalMoves(placedBoard, color).length > 0) return true;
    }
  }
  return false;
}

function buildNotation(
  purchase: PurchasePlacement | null | undefined,
  movingPiece: Piece,
  from: Square,
  to: Square,
  isCapture: boolean,
  promotion: PieceType | null,
  isCheck: boolean,
  isCheckmate: boolean
): string {
  let s = '';
  if (purchase) {
    s += '+';
    if (purchase.type !== 'PAWN') s += PIECE_META[purchase.type].shortCode;
    s += toAlgebraic(purchase.square);
    s += ' · ';
  }
  if (movingPiece.type !== 'PAWN') {
    s += PIECE_META[movingPiece.type].shortCode;
  } else if (isCapture) {
    s += String.fromCharCode(97 + from.col);
  }
  if (isCapture) s += 'x';
  s += toAlgebraic(to);
  if (promotion) s += `=${PIECE_META[promotion].shortCode}`;
  if (isCheckmate) s += '#';
  else if (isCheck) s += '+';
  return s;
}

export function validateAndApplyAction(
  state: GameState,
  action: TurnAction,
  actorColor: PieceColor,
  expectedSequenceNumber: number = state.sequenceNumber
): ActionOutcome {
  if (isFinished(state)) {
    return { accepted: false, reason: 'Match has already ended.', violationCode: 'MATCH_FINISHED' };
  }
  if (state.remainingSeconds <= 0) {
    return { accepted: false, reason: 'Match timer has expired.', violationCode: 'TIMER_EXPIRED' };
  }
  if (expectedSequenceNumber !== state.sequenceNumber) {
    return { accepted: false, reason: 'Out-of-sync or duplicate turn sequence.', violationCode: 'SEQUENCE_MISMATCH' };
  }
  if (actorColor !== state.turn) {
    return { accepted: false, reason: `It is not ${actorColor}'s turn.`, violationCode: 'WRONG_TURN' };
  }

  let workingBoard = state.board;
  let activeLiquidity = liquidityOf(state, actorColor);
  const purchase = action.purchase ?? null;
  if (purchase) {
    const purchaseError = validatePurchase(state, actorColor, purchase.type, purchase.square);
    if (purchaseError) {
      return { accepted: false, reason: purchaseError, violationCode: 'INVALID_PURCHASE' };
    }
    activeLiquidity -= PIECE_META[purchase.type].cost!;
    workingBoard = withPiece(workingBoard, purchase.square, { type: purchase.type, color: actorColor });
  }

  const move = action.move;
  if (!isInside(move.from) || !isInside(move.to)) {
    return { accepted: false, reason: 'Move coordinates are out of bounds.', violationCode: 'INVALID_MOVE' };
  }
  if (sqEqual(move.from, move.to)) {
    return { accepted: false, reason: 'Move destination must differ from origin.', violationCode: 'INVALID_MOVE' };
  }
  const movingPiece = getPieceAt(workingBoard, move.from);
  if (!movingPiece) {
    return { accepted: false, reason: `No piece on ${toAlgebraic(move.from)}.`, violationCode: 'INVALID_MOVE' };
  }
  if (movingPiece.color !== actorColor) {
    return { accepted: false, reason: "Cannot move opponent's piece.", violationCode: 'WRONG_PIECE_OWNER' };
  }
  const capturedPiece = getPieceAt(workingBoard, move.to);
  if (capturedPiece && capturedPiece.color === actorColor) {
    return { accepted: false, reason: 'Cannot capture your own piece.', violationCode: 'SELF_CAPTURE' };
  }
  if (capturedPiece?.type === 'KING') {
    return { accepted: false, reason: 'Illegal king capture state.', violationCode: 'INVALID_MOVE' };
  }

  const pseudoTargets = getPseudoLegalTargets(workingBoard, move.from);
  if (!pseudoTargets.some((t) => sqEqual(t, move.to))) {
    return {
      accepted: false,
      reason: `${PIECE_META[movingPiece.type].displayName} cannot move from ${toAlgebraic(move.from)} to ${toAlgebraic(move.to)}.`,
      violationCode: 'ILLEGAL_MOVE',
    };
  }

  const isPromo = isPromotionSquare(actorColor, movingPiece.type, move.to);
  let resolvedPromotion: PieceType | null = null;
  if (isPromo) {
    const promoTarget = move.promotion ?? 'QUEEN';
    if (promoTarget === 'KING' || promoTarget === 'PAWN') {
      return { accepted: false, reason: 'Invalid promotion piece.', violationCode: 'INVALID_PROMOTION' };
    }
    const activeOfPromo = getActiveCount(workingBoard, actorColor, promoTarget);
    const maxLimit = PIECE_META[promoTarget].maxLimit;
    if (activeOfPromo >= maxLimit) {
      return {
        accepted: false,
        reason: `Cannot promote to ${PIECE_META[promoTarget].displayName}: maximum ${maxLimit}/${maxLimit} already active.`,
        violationCode: 'PROMOTION_LIMIT_EXCEEDED',
      };
    }
    resolvedPromotion = promoTarget;
  } else if (move.promotion) {
    return { accepted: false, reason: 'Promotion is only allowed on the final rank.', violationCode: 'INVALID_PROMOTION' };
  }

  const afterMoveBoard = movePiece(workingBoard, move.from, move.to, resolvedPromotion);
  if (isKingInCheck(afterMoveBoard, actorColor)) {
    return { accepted: false, reason: 'Illegal move: your King remains in check.', violationCode: 'KING_IN_CHECK' };
  }

  // After every completed move, BOTH players receive +1 Liquidity (capped at 10)
  const opponentColor = oppositeColor(actorColor);
  const newActiveLiquidity = Math.min(RoyalemateConfig.MAX_LIQUIDITY, activeLiquidity + RoyalemateConfig.LIQUIDITY_GAIN_PER_TURN);
  const newOpponentLiquidity = Math.min(RoyalemateConfig.MAX_LIQUIDITY, liquidityOf(state, opponentColor) + RoyalemateConfig.LIQUIDITY_GAIN_PER_TURN);

  const newWhiteLiq = actorColor === 'WHITE' ? newActiveLiquidity : newOpponentLiquidity;
  const newBlackLiq = actorColor === 'BLACK' ? newActiveLiquidity : newOpponentLiquidity;

  const nextSequence = state.sequenceNumber + 1;
  const opponentInCheck = isKingInCheck(afterMoveBoard, opponentColor);

  const interimState: GameState = {
    ...state,
    board: afterMoveBoard,
    turn: opponentColor,
    whiteLiquidity: newWhiteLiq,
    blackLiquidity: newBlackLiq,
    sequenceNumber: nextSequence,
    inCheckColor: opponentInCheck ? opponentColor : null,
    lastMoveFrom: move.from,
    lastMoveTo: move.to,
    lastPurchasedSquare: purchase ? purchase.square : null,
  };

  const opponentHasAction = hasAnyLegalTurnAction(interimState, opponentColor);
  const isCheckmate = opponentInCheck && !opponentHasAction;
  const isStalemate = !opponentInCheck && !opponentHasAction;

  const winner: MatchWinner = isCheckmate
    ? actorColor === 'WHITE' ? 'WHITE' : 'BLACK'
    : isStalemate ? 'DRAW' : 'NONE';

  const endReason: EndReason = isCheckmate
    ? 'CHECKMATE'
    : isStalemate ? 'STALEMATE' : 'NONE';

  const notation = buildNotation(
    purchase,
    movingPiece,
    move.from,
    move.to,
    capturedPiece !== null,
    resolvedPromotion,
    opponentInCheck,
    isCheckmate
  );

  const record: MoveRecord = {
    sequenceNumber: nextSequence,
    color: actorColor,
    notation,
    purchasedType: purchase?.type ?? null,
    capturedType: capturedPiece?.type ?? null,
    resultingCheck: opponentInCheck,
    resultingCheckmate: isCheckmate,
  };

  const finalState: GameState = {
    ...interimState,
    winner,
    endReason,
    lastNotation: notation,
    moveHistory: [...state.moveHistory, record],
  };

  return { accepted: true, newState: finalState, record };
}

export function resolveTimerExpiration(state: GameState): GameState {
  if (isFinished(state)) return state;
  const whiteScore = getMaterialScore(state.board, 'WHITE');
  const blackScore = getMaterialScore(state.board, 'BLACK');
  const winner: MatchWinner = whiteScore > blackScore ? 'WHITE' : blackScore > whiteScore ? 'BLACK' : 'DRAW';
  return {
    ...state,
    remainingSeconds: 0,
    winner,
    endReason: 'TIMER_SCORE',
  };
}

export function resignMatchState(state: GameState, resigningColor: PieceColor): GameState {
  if (isFinished(state)) return state;
  const winner: MatchWinner = resigningColor === 'WHITE' ? 'BLACK' : 'WHITE';
  const label = resigningColor === 'WHITE' ? 'White' : 'Black';
  return {
    ...state,
    winner,
    endReason: 'RESIGN',
    sequenceNumber: state.sequenceNumber + 1,
    lastNotation: `${label} resigned`,
  };
}
