import React from 'react';
import {
  BOARD_PALETTES,
  type BoardThemeOption,
  findKing,
  type GameState,
  getPieceAt,
  PIECE_META,
  type PieceColor,
  type PieceType,
  sqEqual,
  sqKey,
  type Square,
  toAlgebraic,
} from '../game/models';

export function ChessBoard({
  state,
  perspective,
  selectedSquare,
  legalTargetKeys,
  placementTargetKeys,
  pendingPurchaseType,
  boardTheme,
  showHints,
  showCoordinates,
  enabled,
  onSquareTapped,
}: {
  state: GameState;
  perspective: PieceColor;
  selectedSquare: Square | null;
  legalTargetKeys: Set<string>;
  placementTargetKeys: Set<string>;
  pendingPurchaseType: PieceType | null;
  boardTheme: BoardThemeOption;
  showHints: boolean;
  showCoordinates: boolean;
  enabled: boolean;
  onSquareTapped: (sq: Square) => void;
}) {
  const palette = BOARD_PALETTES[boardTheme];
  const rowIndices = perspective === 'WHITE' ? [0, 1, 2, 3, 4, 5, 6, 7] : [7, 6, 5, 4, 3, 2, 1, 0];
  const colIndices = perspective === 'WHITE' ? [0, 1, 2, 3, 4, 5, 6, 7] : [7, 6, 5, 4, 3, 2, 1, 0];
  const kingInCheckSq = state.inCheckColor ? findKing(state.board, state.inCheckColor) : null;

  return (
    <div
      className="board-frame"
      style={{
        background: palette.frameOuter,
        borderColor: palette.frameInner,
      }}
      role="grid"
      aria-label="Royalemate chessboard"
    >
      <div className="board-grid">
        {rowIndices.map((boardRow, displayRowIdx) =>
          colIndices.map((boardCol, displayColIdx) => {
            const sq: Square = { row: boardRow, col: boardCol };
            const key = sqKey(sq);
            const isLight = (boardRow + boardCol) % 2 === 0;
            const piece = getPieceAt(state.board, sq);
            const isSelected = sqEqual(selectedSquare, sq);
            const isLegal = showHints && legalTargetKeys.has(key);
            const isPlacement = placementTargetKeys.has(key);
            const isLastMove = sqEqual(state.lastMoveFrom, sq) || sqEqual(state.lastMoveTo, sq);
            const isPurchased = sqEqual(state.lastPurchasedSquare, sq);
            const isCheckKing = sqEqual(kingInCheckSq, sq);

            let bg = isLight ? palette.lightSquare : palette.darkSquare;
            if (isSelected) bg = '#C9A24B';
            else if (isPlacement) bg = isLight ? '#6EC3E8' : '#256991';
            else if (isLastMove) bg = isLight ? '#D7C48B' : '#4E5B75';

            const coordColor = isLight ? palette.darkSquare : palette.lightSquare;
            const glyph = piece ? PIECE_META[piece.type].blackGlyph : '';

            return (
              <button
                key={key}
                type="button"
                className={`board-sq ${isPlacement ? 'placement' : ''} ${isCheckKing ? 'check-king' : ''}`}
                style={{ backgroundColor: bg }}
                disabled={!enabled}
                onClick={() => onSquareTapped(sq)}
                aria-label={`${toAlgebraic(sq)}${piece ? ` ${piece.color} ${piece.type}` : ''}`}
              >
                {isCheckKing && (
                  <div
                    style={{
                      position: 'absolute',
                      inset: 0,
                      background: 'radial-gradient(circle, rgba(244,63,94,0.68) 0%, transparent 78%)',
                      pointerEvents: 'none',
                    }}
                  />
                )}

                {isPlacement && !piece && pendingPurchaseType ? (
                  <span
                    style={{
                      fontSize: 'clamp(18px, 6.2vw, 30px)',
                      color: 'rgba(224, 247, 255, 0.85)',
                      pointerEvents: 'none',
                    }}
                  >
                    {PIECE_META[pendingPurchaseType].blackGlyph}
                  </span>
                ) : isLegal ? (
                  !piece ? (
                    <span className="legal-dot" />
                  ) : (
                    <span className="legal-capture-ring" />
                  )
                ) : null}

                {piece && (
                  <span
                    className={`piece-token ${piece.color === 'WHITE' ? 'white' : 'black'} ${isPurchased ? 'purchased' : ''}`}
                    style={{ fontSize: 'clamp(18px, 6.4vw, 32px)' }}
                  >
                    {glyph}
                  </span>
                )}

                {showCoordinates && displayColIdx === 0 && (
                  <span className="coord-rank" style={{ color: coordColor, opacity: 0.85 }}>
                    {8 - boardRow}
                  </span>
                )}
                {showCoordinates && displayRowIdx === 7 && (
                  <span className="coord-file" style={{ color: coordColor, opacity: 0.85 }}>
                    {String.fromCharCode(97 + boardCol)}
                  </span>
                )}
              </button>
            );
          })
        )}
      </div>
    </div>
  );
}
