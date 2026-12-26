import {
  type AiDifficulty,
  type BoardState,
  findKing,
  type GameState,
  getPieceAt,
  homeRankRow,
  isFinished,
  liquidityOf,
  type MatchWinner,
  type MoveAction,
  movePiece,
  oppositeColor,
  PIECE_META,
  type PieceColor,
  type PieceType,
  PURCHASABLE_ORDER,
  RoyalemateConfig,
  sqEqual,
  sqFromIndex,
  type Square,
  type TurnAction,
  withPiece,
} from './models.ts';
import {
  canPurchasePiece,
  getActiveCount,
  getAllLegalMoves,
  getMaterialScore,
  getValidPlacementSquares,
  isKingInCheck,
  isSquareAttacked,
  validateAndApplyAction,
} from './rulesEngine.ts';

function winnerFor(color: PieceColor): MatchWinner {
  return color === 'WHITE' ? 'WHITE' : 'BLACK';
}

function randomRange(min: number, max: number): number {
  return min + Math.random() * (max - min);
}

function placementSquareHeuristic(board: BoardState, sq: Square, color: PieceColor): number {
  const centerBonus = 3.5 - Math.abs(sq.col - 3.5);
  const kingSq = findKing(board, color);
  const nearKingBonus = kingSq && Math.abs(sq.col - kingSq.col) <= 2 ? 1.5 : 0;
  return centerBonus + nearKingBonus;
}

function moveScoreHint(board: BoardState, move: MoveAction, color: PieceColor): number {
  let score = 0;
  const captured = getPieceAt(board, move.to);
  if (captured) score += PIECE_META[captured.type].endgameValue * 100;
  if (move.promotion) score += PIECE_META[move.promotion].endgameValue * 90;
  const next = movePiece(board, move.from, move.to, move.promotion);
  if (isKingInCheck(next, oppositeColor(color))) score += 120;
  score += (3.5 - Math.abs(move.to.col - 3.5)) * 4;
  score += (3.5 - Math.abs(move.to.row - 3.5)) * 2.5;
  return score;
}

function shouldConsiderPurchase(
  state: GameState,
  color: PieceColor,
  type: PieceType,
  difficulty: AiDifficulty
): boolean {
  const balance = liquidityOf(state, color);
  const timeUrgent = state.remainingSeconds <= 180;
  if (state.inCheckColor === color || balance >= 9 || timeUrgent) return true;
  if (difficulty === 'BEGINNER') return true;
  if (difficulty === 'INTERMEDIATE') return type !== 'PAWN' || balance <= 3;
  switch (type) {
    case 'QUEEN':
    case 'KNIGHT':
      return true;
    case 'ROOK':
      return balance >= 4;
    case 'BISHOP':
      return balance >= 3;
    case 'PAWN':
      return balance >= 8 || getActiveCount(state.board, color, 'PAWN') < 2;
    case 'KING':
      return false;
  }
}

function generateCandidateTurnActions(
  state: GameState,
  color: PieceColor,
  difficulty: AiDifficulty
): TurnAction[] {
  const actions: TurnAction[] = [];

  const directMoves = getAllLegalMoves(state.board, color)
    .sort((a, b) => moveScoreHint(state.board, b, color) - moveScoreHint(state.board, a, color))
    .slice(0, difficulty === 'EXPERT' ? 24 : 18);
  for (const m of directMoves) {
    actions.push({ purchase: null, move: m });
  }

  const balance = liquidityOf(state, color);
  const emptyRank1 = getValidPlacementSquares(state.board, color);
  if (emptyRank1.length > 0 && balance >= 1) {
    const buyable = PURCHASABLE_ORDER
      .filter((t) => canPurchasePiece(state, color, t))
      .filter((t) => shouldConsiderPurchase(state, color, t, difficulty));

    const rankedSquares = emptyRank1
      .slice()
      .sort((a, b) => placementSquareHeuristic(state.board, b, color) - placementSquareHeuristic(state.board, a, color))
      .slice(0, difficulty === 'EXPERT' ? 4 : 2);

    for (const type of buyable) {
      for (const sq of rankedSquares) {
        const tempBoard = withPiece(state.board, sq, { type, color });
        const movesAfterBuy = getAllLegalMoves(tempBoard, color)
          .sort((a, b) => {
            const bonusA = sqEqual(a.from, sq) ? 40 : 0;
            const bonusB = sqEqual(b.from, sq) ? 40 : 0;
            return moveScoreHint(tempBoard, b, color) + bonusB - (moveScoreHint(tempBoard, a, color) + bonusA);
          })
          .slice(0, difficulty === 'EXPERT' ? 6 : 3);

        for (const m of movesAfterBuy) {
          actions.push({ purchase: { type, square: sq }, move: m });
        }
      }
    }
  }

  // Deduplicate by key
  const seen = new Set<string>();
  const unique: TurnAction[] = [];
  for (const a of actions) {
    const k = `${a.purchase ? `${a.purchase.type}@${a.purchase.square.row},${a.purchase.square.col}` : '-'}|${a.move.from.row},${a.move.from.col}-${a.move.to.row},${a.move.to.col}=${a.move.promotion ?? ''}`;
    if (!seen.has(k)) {
      seen.add(k);
      unique.push(a);
    }
  }
  return unique.slice(0, difficulty === 'EXPERT' ? 64 : 40);
}

function evaluatePosition(state: GameState, perspective: PieceColor, difficulty: AiDifficulty): number {
  const opp = oppositeColor(perspective);
  if (isFinished(state)) {
    if (state.winner === winnerFor(perspective)) return 95000;
    if (state.winner === 'DRAW') return 0;
    return -95000;
  }

  const timeUrgent = state.remainingSeconds <= 180;
  const materialWeight = timeUrgent ? 180 : 120;
  let score = (getMaterialScore(state.board, perspective) - getMaterialScore(state.board, opp)) * materialWeight;

  const liquidityWeight = timeUrgent ? 15 : 58;
  const myLiq = liquidityOf(state, perspective);
  const oppLiq = liquidityOf(state, opp);
  score += (myLiq - oppLiq) * liquidityWeight;
  if (myLiq >= 9 && !timeUrgent) score -= 22;

  for (let idx = 0; idx < 64; idx++) {
    const p = state.board[idx];
    if (!p) continue;
    const sq = sqFromIndex(idx);
    const sign = p.color === perspective ? 1 : -1;
    const center = (3.5 - Math.abs(sq.col - 3.5)) + (3.5 - Math.abs(sq.row - 3.5));
    const advance = p.color === 'WHITE' ? 7 - sq.row : sq.row;

    let pos = 0;
    switch (p.type) {
      case 'PAWN': pos = advance * 14 + center * 3; break;
      case 'KNIGHT': pos = center * 14; break;
      case 'BISHOP': pos = center * 9; break;
      case 'ROOK': pos = advance * 5 + center * 4; break;
      case 'QUEEN': pos = center * 6; break;
      case 'KING': pos = -Math.abs(sq.row - homeRankRow(p.color)) * 18; break;
    }
    score += sign * pos;
  }

  if (state.inCheckColor === opp) score += 85;
  if (state.inCheckColor === perspective) score -= 110;

  if (difficulty === 'ADVANCED' || difficulty === 'EXPERT') {
    const myMob = getAllLegalMoves(state.board, perspective).length;
    const oppMob = getAllLegalMoves(state.board, opp).length;
    score += (myMob - oppMob) * 3.2;
  }
  return score;
}

function worstOpponentReplyScore(
  stateAfterMyMove: GameState,
  myColor: PieceColor,
  depth: number,
  difficulty: AiDifficulty
): number {
  if (isFinished(stateAfterMyMove)) {
    if (stateAfterMyMove.winner === winnerFor(myColor)) return 95000;
    if (stateAfterMyMove.winner === 'DRAW') return 0;
    return -95000;
  }
  if (depth <= 0) return evaluatePosition(stateAfterMyMove, myColor, difficulty);

  const opp = oppositeColor(myColor);
  const oppMoves = getAllLegalMoves(stateAfterMyMove.board, opp)
    .sort((a, b) => moveScoreHint(stateAfterMyMove.board, b, opp) - moveScoreHint(stateAfterMyMove.board, a, opp))
    .slice(0, difficulty === 'EXPERT' ? 10 : 6);

  const oppActions: TurnAction[] = oppMoves.map((m) => ({ purchase: null, move: m }));

  if (difficulty === 'EXPERT' || difficulty === 'ADVANCED') {
    const oppLiq = liquidityOf(stateAfterMyMove, opp);
    const oppEmpty = getValidPlacementSquares(stateAfterMyMove.board, opp);
    const threatType: PieceType | null =
      oppLiq >= 7 && canPurchasePiece(stateAfterMyMove, opp, 'QUEEN')
        ? 'QUEEN'
        : oppLiq >= 5 && canPurchasePiece(stateAfterMyMove, opp, 'KNIGHT')
          ? 'KNIGHT'
          : null;

    if (threatType && oppEmpty.length > 0) {
      let bestSq = oppEmpty[0];
      let bestScore = -Infinity;
      for (const sq of oppEmpty) {
        const s = placementSquareHeuristic(stateAfterMyMove.board, sq, opp);
        if (s > bestScore) {
          bestScore = s;
          bestSq = sq;
        }
      }
      const temp = withPiece(stateAfterMyMove.board, bestSq, { type: threatType, color: opp });
      const replies = getAllLegalMoves(temp, opp).sort(
        (a, b) => moveScoreHint(temp, b, opp) - moveScoreHint(temp, a, opp)
      );
      if (replies.length > 0) {
        oppActions.push({ purchase: { type: threatType, square: bestSq }, move: replies[0] });
      }
    }
  }

  if (oppActions.length === 0) return evaluatePosition(stateAfterMyMove, myColor, difficulty);

  let worstForMe = Infinity;
  for (const oppAction of oppActions) {
    const out = validateAndApplyAction(stateAfterMyMove, oppAction, opp);
    if (out.accepted) {
      const ev = evaluatePosition(out.newState, myColor, difficulty);
      if (ev < worstForMe) worstForMe = ev;
    }
  }
  return Number.isFinite(worstForMe) ? worstForMe : evaluatePosition(stateAfterMyMove, myColor, difficulty);
}

function evaluateTacticalBonus(before: GameState, after: GameState, action: TurnAction, color: PieceColor): number {
  let bonus = 0;
  if (action.purchase && sqEqual(action.move.from, action.purchase.square)) bonus += 12;
  const movedPiece = getPieceAt(after.board, action.move.to);
  if (movedPiece && movedPiece.type !== 'PAWN') {
    const attacked = isSquareAttacked(after.board, action.move.to, oppositeColor(color));
    const defended = isSquareAttacked(after.board, action.move.to, color);
    if (attacked && !defended) bonus -= PIECE_META[movedPiece.type].endgameValue * 45;
  }
  if (liquidityOf(before, color) === RoyalemateConfig.MAX_LIQUIDITY && action.purchase) bonus += 25;
  return bonus;
}

export function chooseBestAction(
  state: GameState,
  color: PieceColor,
  difficulty: AiDifficulty
): TurnAction | null {
  if (isFinished(state) || state.turn !== color) return null;
  const candidates = generateCandidateTurnActions(state, color, difficulty);
  if (candidates.length === 0) return null;

  const scored: { action: TurnAction; score: number }[] = [];
  for (const action of candidates) {
    const out = validateAndApplyAction(state, action, color);
    if (!out.accepted) continue;
    const next = out.newState;
    let baseScore: number;
    if (next.endReason === 'CHECKMATE' && next.winner === winnerFor(color)) {
      baseScore = 100000;
    } else if (next.endReason === 'STALEMATE') {
      baseScore = -50;
    } else if (difficulty === 'BEGINNER') {
      baseScore = evaluatePosition(next, color, difficulty) + randomRange(-240, 240);
    } else if (difficulty === 'INTERMEDIATE') {
      baseScore = worstOpponentReplyScore(next, color, 1, difficulty) + randomRange(-65, 65);
    } else if (difficulty === 'ADVANCED') {
      baseScore = worstOpponentReplyScore(next, color, 1, difficulty) + randomRange(-18, 18);
    } else {
      baseScore =
        worstOpponentReplyScore(next, color, 1, difficulty) +
        evaluateTacticalBonus(state, next, action, color);
    }
    scored.push({ action, score: baseScore });
  }

  if (scored.length === 0) return null;
  scored.sort((a, b) => b.score - a.score);

  if (difficulty === 'BEGINNER') {
    const pool = scored.slice(0, Math.min(6, scored.length));
    return pool[Math.floor(Math.random() * pool.length)].action;
  }
  if (difficulty === 'INTERMEDIATE') {
    const pool = scored.slice(0, Math.min(3, scored.length));
    return pool[Math.floor(Math.random() * pool.length)].action;
  }
  if (difficulty === 'ADVANCED') {
    if (scored.length > 1 && scored[0].score < 50000 && Math.random() < 0.12) {
      return scored[1].action;
    }
    return scored[0].action;
  }
  return scored[0].action;
}
