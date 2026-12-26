import React, { useState } from 'react';
import { Scale } from 'lucide-react';
import {
  type BoardState,
  END_REASON_LABELS,
  GAME_MODE_META,
  type GameMode,
  type GameState,
  getPieceImageUrl,
  type MoveRecord,
  PIECE_META,
  type PieceColor,
  type PieceType,
  PROMOTION_ORDER,
  SECURITY_LEVEL_LABELS,
  type SecurityEvent,
  type SecurityViolationLevel,
} from '../game/models';
import { getActiveCount, getMaterialScore } from '../game/rulesEngine';
import { GoldButton } from './RoyalComponents';

export function PromotionDialog({
  board,
  color,
  onSelect,
  onDismiss,
}: {
  board: BoardState;
  color: PieceColor;
  onSelect: (t: PieceType) => void;
  onDismiss: () => void;
}) {
  return (
    <div className="modal-backdrop">
      <div className="modal-card" style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
        <h3 className="font-display" style={{ margin: 0, textAlign: 'center', color: 'var(--champagne)', fontSize: 22 }}>
          Pawn Promotion
        </h3>
        <p style={{ margin: 0, textAlign: 'center', color: 'var(--silver)', fontSize: 13 }}>
          Piece limits are enforced strictly (max 4 active Queens).
        </p>
        <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
          {PROMOTION_ORDER.map((type) => {
            const meta = PIECE_META[type];
            const active = getActiveCount(board, color, type);
            const allowed = active < meta.maxLimit;
            return (
              <button
                key={type}
                type="button"
                disabled={!allowed}
                onClick={() => onSelect(type)}
                style={{
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'space-between',
                  padding: '12px 14px',
                  borderRadius: 12,
                  background: allowed ? 'var(--sapphire-elevated)' : 'rgba(7,11,22,0.65)',
                  border: `1px solid ${allowed ? 'rgba(226,185,95,0.5)' : 'rgba(244,63,94,0.5)'}`,
                  cursor: allowed ? 'pointer' : 'not-allowed',
                  color: allowed ? 'var(--ivory)' : 'var(--muted)',
                }}
              >
                <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
                  <img
                    className="piece-sprite-ui"
                    src={getPieceImageUrl(type, color)}
                    alt=""
                    aria-hidden="true"
                    draggable={false}
                    style={{
                      width: 38,
                      height: 38,
                      opacity: allowed ? 1 : 0.35,
                      filter: allowed ? 'drop-shadow(0 2px 4px rgba(0,0,0,0.5))' : 'grayscale(1)',
                    }}
                  />
                  <div style={{ textAlign: 'left' }}>
                    <div style={{ fontWeight: 700, fontSize: 15 }}>{meta.displayName}</div>
                    <div style={{ fontSize: 11, color: allowed ? 'var(--silver)' : 'var(--crimson)' }}>
                      Active: {active}/{meta.maxLimit} · Value {meta.endgameValue}
                    </div>
                  </div>
                </div>
                <span style={{ fontWeight: 700, fontSize: 13, color: allowed ? 'var(--emerald)' : 'var(--crimson)' }}>
                  {allowed ? 'Select' : 'MAX'}
                </span>
              </button>
            );
          })}
        </div>
        <button type="button" className="outline-btn" onClick={onDismiss}>Cancel</button>
      </div>
    </div>
  );
}

export function MatchResultDialog({
  state,
  mode,
  localPlayerColor,
  ratingDelta,
  onExit,
  onPlayAgain,
}: {
  state: GameState;
  mode: GameMode;
  localPlayerColor: PieceColor;
  ratingDelta: number | null;
  onExit: () => void;
  onPlayAgain: () => void;
}) {
  const whiteScore = getMaterialScore(state.board, 'WHITE');
  const blackScore = getMaterialScore(state.board, 'BLACK');
  const isDraw = state.winner === 'DRAW';
  const didWin = state.winner === localPlayerColor;
  const title = isDraw ? 'ROYAL DRAW' : mode === 'LOCAL' ? `${state.winner} WINS!` : didWin ? 'VICTORY!' : 'DEFEAT';
  const accent = isDraw ? 'var(--cyan)' : didWin || mode === 'LOCAL' ? 'var(--champagne)' : 'var(--crimson)';

  return (
    <div className="modal-backdrop">
      <div
        className="modal-card"
        style={{ borderColor: accent, textAlign: 'center', display: 'flex', flexDirection: 'column', gap: 12 }}
      >
        <div style={{ display: 'flex', justifyContent: 'center', alignItems: 'center', height: 58 }}>
          {isDraw ? (
            <Scale size={44} color={accent} strokeWidth={1.8} aria-hidden="true" />
          ) : (
            <img
              className="piece-sprite-ui"
              src={getPieceImageUrl('QUEEN', state.winner === 'BLACK' ? 'BLACK' : 'WHITE')}
              alt=""
              aria-hidden="true"
              draggable={false}
              style={{
                width: 58,
                height: 58,
                filter: `drop-shadow(0 0 12px ${accent}) drop-shadow(0 3px 6px rgba(0,0,0,0.55))`,
              }}
            />
          )}
        </div>
        <h3 className="font-display" style={{ margin: 0, fontSize: 28, color: accent }}>{title}</h3>
        <div style={{ fontSize: 15, fontWeight: 600, color: 'var(--ivory)' }}>
          {END_REASON_LABELS[state.endReason]}
        </div>
        <div style={{ background: 'var(--sapphire-elevated)', borderRadius: 14, padding: 14 }}>
          <div style={{ fontSize: 11, color: 'var(--silver)', marginBottom: 8 }}>
            {state.endReason === 'TIMER_SCORE' ? 'Endgame Piece Value (Liquidity Excluded)' : 'Final Material Balance'}
          </div>
          <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-evenly' }}>
            <div>
              <div style={{ fontSize: 11, color: 'var(--silver)' }}>WHITE</div>
              <div className="font-display" style={{ fontSize: 22, color: 'var(--champagne)' }}>{whiteScore} pts</div>
            </div>
            <span style={{ color: 'var(--muted)' }}>vs</span>
            <div>
              <div style={{ fontSize: 11, color: 'var(--silver)' }}>BLACK</div>
              <div className="font-display" style={{ fontSize: 22, color: 'var(--champagne)' }}>{blackScore} pts</div>
            </div>
          </div>
        </div>
        {ratingDelta !== null && GAME_MODE_META[mode].isRanked && (
          <div
            style={{
              padding: '6px 14px',
              borderRadius: 10,
              background: ratingDelta >= 0 ? 'rgba(52,211,153,0.16)' : 'rgba(244,63,94,0.16)',
              color: ratingDelta >= 0 ? 'var(--emerald)' : 'var(--crimson)',
              fontWeight: 700,
              fontSize: 14,
              alignSelf: 'center',
            }}
          >
            Ranked Elo: {ratingDelta >= 0 ? `+${ratingDelta}` : ratingDelta}
          </div>
        )}
        <div style={{ fontSize: 13, color: 'var(--silver)' }}>Turns played: {state.sequenceNumber}</div>
        <div style={{ display: 'flex', gap: 10 }}>
          <button type="button" className="outline-btn" style={{ flex: 1 }} onClick={onExit}>
            Menu
          </button>
          {!GAME_MODE_META[mode].isOnline && (
            <GoldButton style={{ flex: 1 }} onClick={onPlayAgain}>
              Rematch
            </GoldButton>
          )}
        </div>
      </div>
    </div>
  );
}

export function ResignDialog({
  onConfirm,
  onCancel,
}: {
  onConfirm: () => void;
  onCancel: () => void;
}) {
  return (
    <div className="modal-backdrop">
      <div className="modal-card" style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
        <h3 className="font-display" style={{ margin: 0, color: 'var(--champagne)', fontSize: 22 }}>
          Resign Match?
        </h3>
        <p style={{ margin: 0, color: 'var(--silver)', fontSize: 14 }}>
          Resigning immediately ends this match and awards the win to your opponent.
        </p>
        <div style={{ display: 'flex', gap: 10, justifyContent: 'flex-end' }}>
          <button type="button" className="outline-btn" onClick={onCancel}>Keep Playing</button>
          <button
            type="button"
            className="outline-btn"
            style={{ borderColor: 'var(--crimson)', color: 'var(--crimson)' }}
            onClick={onConfirm}
          >
            Resign
          </button>
        </div>
      </div>
    </div>
  );
}

export function MoveAndSecurityDialog({
  moves,
  events,
  securityLevel,
  rejectedCount,
  onDismiss,
}: {
  moves: MoveRecord[];
  events: SecurityEvent[];
  securityLevel: SecurityViolationLevel;
  rejectedCount: number;
  onDismiss: () => void;
}) {
  const [tab, setTab] = useState<'MOVES' | 'SECURITY'>('MOVES');
  return (
    <div className="modal-backdrop" onClick={onDismiss}>
      <div
        className="modal-card"
        style={{ display: 'flex', flexDirection: 'column', gap: 12 }}
        onClick={(e) => e.stopPropagation()}
      >
        <h3 className="font-display" style={{ margin: 0, color: 'var(--champagne)', fontSize: 20 }}>
          Match Log & Security
        </h3>
        <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 6, background: 'var(--sapphire-elevated)', padding: 4, borderRadius: 10 }}>
          {(['MOVES', 'SECURITY'] as const).map((t) => (
            <button
              key={t}
              type="button"
              onClick={() => setTab(t)}
              style={{
                border: 'none',
                borderRadius: 8,
                padding: '9px 6px',
                fontWeight: 700,
                fontSize: 13,
                cursor: 'pointer',
                background: tab === t ? 'rgba(226,185,95,0.22)' : 'transparent',
                color: tab === t ? 'var(--champagne)' : 'var(--silver)',
              }}
            >
              {t === 'MOVES' ? `Moves (${moves.length})` : 'Integrity'}
            </button>
          ))}
        </div>
        <div style={{ maxHeight: 280, overflowY: 'auto', display: 'flex', flexDirection: 'column', gap: 6 }}>
          {tab === 'MOVES' ? (
            moves.length === 0 ? (
              <p style={{ color: 'var(--silver)', fontSize: 13, margin: '12px 0' }}>No moves played yet.</p>
            ) : (
              moves.map((m) => (
                <div
                  key={m.sequenceNumber}
                  style={{
                    display: 'flex',
                    justifyContent: 'space-between',
                    background: 'var(--sapphire-elevated)',
                    padding: '7px 10px',
                    borderRadius: 8,
                    fontSize: 13,
                  }}
                >
                  <span style={{ color: 'var(--muted)' }}>#{m.sequenceNumber} {m.color}</span>
                  <span style={{ fontWeight: 700, color: 'var(--ivory)' }}>{m.notation}</span>
                </div>
              ))
            )
          ) : (
            <>
              <div
                style={{
                  fontSize: 13,
                  fontWeight: 700,
                  color: securityLevel === 'CLEAN' ? 'var(--emerald)' : 'var(--amber)',
                  marginBottom: 4,
                }}
              >
                Status: {SECURITY_LEVEL_LABELS[securityLevel]} · Blocked attempts: {rejectedCount}
              </div>
              {events.slice().reverse().map((ev, i) => (
                <div
                  key={i}
                  style={{
                    display: 'flex',
                    justifyContent: 'space-between',
                    background: ev.valid ? 'var(--sapphire-elevated)' : 'rgba(244,63,94,0.16)',
                    padding: '7px 10px',
                    borderRadius: 8,
                    fontSize: 12,
                  }}
                >
                  <span style={{ color: 'var(--ivory)' }}>{ev.actionSummary}</span>
                  <span style={{ color: ev.valid ? 'var(--emerald)' : 'var(--crimson)', fontWeight: 700 }}>
                    {ev.valid ? 'OK' : 'REJECT'}
                  </span>
                </div>
              ))}
            </>
          )}
        </div>
        <GoldButton onClick={onDismiss}>Close</GoldButton>
      </div>
    </div>
  );
}
