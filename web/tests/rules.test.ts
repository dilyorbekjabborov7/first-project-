import assert from 'node:assert/strict';
import test from 'node:test';
import {
  type BoardState,
  sqIndex,
  toCompactString,
  withPiece,
} from '../src/game/models.ts';
import {
  createInitialState,
  getActiveCount,
  getMaterialScore,
  resolveTimerExpiration,
  validateAndApplyAction,
} from '../src/game/rulesEngine.ts';
import { chooseBestAction } from '../src/game/aiEngine.ts';
import { calculateEloDelta } from '../src/game/elo.ts';
import { AntiCheatGuard } from '../src/game/antiCheat.ts';

function emptyBoard(): BoardState {
  return new Array(64).fill(null);
}

test('initial setup matches Royalemate v2.0 spec', () => {
  const s = createInitialState();
  assert.equal(s.whiteLiquidity, 5);
  assert.equal(s.blackLiquidity, 5);
  assert.equal(s.remainingSeconds, 900);
  assert.equal(getActiveCount(s.board, 'WHITE', 'KING'), 1);
  assert.equal(getActiveCount(s.board, 'BLACK', 'KING'), 1);
  assert.equal(getActiveCount(s.board, 'WHITE', 'PAWN'), 3);
  assert.equal(getActiveCount(s.board, 'BLACK', 'PAWN'), 3);
  assert.equal(
    toCompactString(s.board),
    '....k......ppp.....................................PPP......K...'
  );
});

test('liquidity deducts cost, adds +1 to both players, and caps at 10', () => {
  const base = { ...createInitialState(), whiteLiquidity: 10, blackLiquidity: 10 };
  const out = validateAndApplyAction(
    base,
    { purchase: { type: 'QUEEN', square: { row: 7, col: 3 } }, move: { from: { row: 7, col: 3 }, to: { row: 5, col: 1 } } },
    'WHITE'
  );
  assert.equal(out.accepted, true);
  if (out.accepted) {
    // 10 - 7 + 1 = 4 for White; min(10, 10 + 1) = 10 for Black
    assert.equal(out.newState.whiteLiquidity, 4);
    assert.equal(out.newState.blackLiquidity, 10);
    assert.equal(out.newState.turn, 'BLACK');
    assert.equal(out.newState.sequenceNumber, 1);
  }
});

test('purchasing rejects wrong rank or occupied square', () => {
  const base = createInitialState();
  const wrongRank = validateAndApplyAction(
    base,
    { purchase: { type: 'PAWN', square: { row: 5, col: 0 } }, move: { from: { row: 6, col: 4 }, to: { row: 5, col: 4 } } },
    'WHITE'
  );
  assert.equal(wrongRank.accepted, false);

  const occupied = validateAndApplyAction(
    base,
    { purchase: { type: 'PAWN', square: { row: 7, col: 4 } }, move: { from: { row: 6, col: 4 }, to: { row: 5, col: 4 } } },
    'WHITE'
  );
  assert.equal(occupied.accepted, false);
});

test('queen promotion respects max 4 active Queens limit', () => {
  let b = emptyBoard();
  b = withPiece(b, { row: 7, col: 4 }, { type: 'KING', color: 'WHITE' });
  b = withPiece(b, { row: 0, col: 7 }, { type: 'KING', color: 'BLACK' });
  // 4 active White Queens
  b = withPiece(b, { row: 5, col: 0 }, { type: 'QUEEN', color: 'WHITE' });
  b = withPiece(b, { row: 5, col: 1 }, { type: 'QUEEN', color: 'WHITE' });
  b = withPiece(b, { row: 5, col: 2 }, { type: 'QUEEN', color: 'WHITE' });
  b = withPiece(b, { row: 5, col: 3 }, { type: 'QUEEN', color: 'WHITE' });
  // White Pawn ready to promote on a8
  b = withPiece(b, { row: 1, col: 0 }, { type: 'PAWN', color: 'WHITE' });

  const state = { ...createInitialState(), board: b };
  const rejectQ = validateAndApplyAction(
    state,
    { move: { from: { row: 1, col: 0 }, to: { row: 0, col: 0 }, promotion: 'QUEEN' } },
    'WHITE'
  );
  assert.equal(rejectQ.accepted, false);

  const allowN = validateAndApplyAction(
    state,
    { move: { from: { row: 1, col: 0 }, to: { row: 0, col: 0 }, promotion: 'KNIGHT' } },
    'WHITE'
  );
  assert.equal(allowN.accepted, true);
  if (allowN.accepted) {
    assert.equal(allowN.newState.board[sqIndex({ row: 0, col: 0 })]?.type, 'KNIGHT');
  }
});

test('checkmate ends match and anti-cheat rejects duplicate sequence replay', () => {
  let b = emptyBoard();
  b = withPiece(b, { row: 0, col: 7 }, { type: 'KING', color: 'BLACK' });
  b = withPiece(b, { row: 0, col: 6 }, { type: 'KNIGHT', color: 'BLACK' }); // blocks g8 escape & purchase
  b = withPiece(b, { row: 2, col: 6 }, { type: 'KING', color: 'WHITE' });
  b = withPiece(b, { row: 2, col: 7 }, { type: 'QUEEN', color: 'WHITE' });

  const state = { ...createInitialState(), board: b, whiteLiquidity: 0, blackLiquidity: 0 };
  const out = validateAndApplyAction(
    state,
    { move: { from: { row: 2, col: 7 }, to: { row: 1, col: 7 } } },
    'WHITE',
    0
  );
  assert.equal(out.accepted, true);
  if (out.accepted) {
    assert.equal(out.newState.endReason, 'CHECKMATE');
    assert.equal(out.newState.winner, 'WHITE');

    const replay = validateAndApplyAction(
      out.newState,
      { move: { from: { row: 1, col: 7 }, to: { row: 2, col: 7 } } },
      'BLACK',
      0
    );
    assert.equal(replay.accepted, false);
  }
});

test('timer expiration scores surviving pieces only (Knight=5 > Rook=4, Liquidity excluded)', () => {
  let b = emptyBoard();
  b = withPiece(b, { row: 7, col: 4 }, { type: 'KING', color: 'WHITE' });
  b = withPiece(b, { row: 5, col: 4 }, { type: 'KNIGHT', color: 'WHITE' });
  b = withPiece(b, { row: 0, col: 4 }, { type: 'KING', color: 'BLACK' });
  b = withPiece(b, { row: 2, col: 4 }, { type: 'ROOK', color: 'BLACK' });

  const state = { ...createInitialState(), board: b, whiteLiquidity: 0, blackLiquidity: 10, remainingSeconds: 0 };
  assert.equal(getMaterialScore(b, 'WHITE'), 5);
  assert.equal(getMaterialScore(b, 'BLACK'), 4);

  const finished = resolveTimerExpiration(state);
  assert.equal(finished.endReason, 'TIMER_SCORE');
  assert.equal(finished.winner, 'WHITE');
});

test('AI chooses legal actions and Elo + AntiCheat behave accurately', () => {
  const s = createInitialState();
  const move = chooseBestAction(s, 'WHITE', 'INTERMEDIATE');
  assert.ok(move !== null);
  const out = validateAndApplyAction(s, move!, 'WHITE');
  assert.equal(out.accepted, true);

  assert.ok(calculateEloDelta(1200, 1200, 1) > 0);
  assert.ok(calculateEloDelta(1200, 1200, 0) < 0);

  const guard = new AntiCheatGuard();
  guard.recordRejected(0, 'A', 'r');
  guard.recordRejected(0, 'B', 'r');
  assert.equal(guard.statusLevel, 'WARNING');
});
