import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  ArrowLeft,
  Droplets,
  Flag,
  History,
  RotateCw,
  Shield,
  Timer,
  Undo2,
} from 'lucide-react';
import {
  AI_DIFFICULTY_META,
  type EndReason,
  fromCompactString,
  GAME_MODE_META,
  type GameMode,
  type GameState,
  getPieceImageUrl,
  isFinished,
  liquidityOf,
  oppositeColor,
  PIECE_META,
  type PieceColor,
  type PieceType,
  PURCHASABLE_ORDER,
  type PurchasePlacement,
  RoyalemateConfig,
  SECURITY_LEVEL_LABELS,
  type SecurityEvent,
  type SecurityViolationLevel,
  sqEqual,
  sqKey,
  type Square,
  toAlgebraic,
  type TurnAction,
  withLiquidity,
  withPiece,
} from '../game/models';
import {
  createInitialState,
  getActiveCount,
  getAvailablePromotionTypes,
  getLegalTargetsFrom,
  getMaterialScore,
  getTotalActiveCount,
  getValidPlacementSquares,
  isKingInCheck,
  isPromotionSquare,
  resignMatchState,
  resolveTimerExpiration,
  validateAndApplyAction,
  validatePurchase,
} from '../game/rulesEngine';
import { chooseBestAction } from '../game/aiEngine';
import { AntiCheatGuard } from '../game/antiCheat';
import { triggerFeedback } from '../game/sound';
import { commitCloudMove, subscribeRoom } from '../data/firebaseClient';
import type { MatchRoom, UserProfile } from '../data/types';
import { ChessBoard } from '../components/ChessBoard';
import { LiquidityBar } from '../components/RoyalComponents';
import {
  MatchResultDialog,
  MoveAndSecurityDialog,
  PromotionDialog,
  ResignDialog,
} from '../components/GameplayDialogs';

function roomToGameState(room: MatchRoom, existingHistory: GameState['moveHistory'] = []): GameState {
  let board = createInitialState().board;
  try {
    board = fromCompactString(room.boardCompact);
  } catch {
    // keep default
  }
  const checkColor: PieceColor | null = isKingInCheck(board, 'WHITE')
    ? 'WHITE'
    : isKingInCheck(board, 'BLACK')
      ? 'BLACK'
      : null;

  return {
    board,
    turn: room.turn,
    whiteLiquidity: Math.max(0, Math.min(RoyalemateConfig.MAX_LIQUIDITY, room.whiteLiquidity)),
    blackLiquidity: Math.max(0, Math.min(RoyalemateConfig.MAX_LIQUIDITY, room.blackLiquidity)),
    remainingSeconds: Math.max(0, Math.min(RoyalemateConfig.MATCH_DURATION_SECONDS, room.remainingSeconds)),
    sequenceNumber: room.sequenceNumber,
    winner: room.winnerColor,
    endReason: (room.endReason as EndReason) || 'NONE',
    inCheckColor: checkColor,
    lastMoveFrom: null,
    lastMoveTo: null,
    lastPurchasedSquare: null,
    lastNotation: room.lastMoveNotation || '',
    moveHistory: existingHistory,
  };
}

export function GameplayScreen({
  mode,
  onlineRoomInitial,
  profile,
  onRecordResult,
  onExitToMenu,
  onPlayAgain,
}: {
  mode: GameMode;
  onlineRoomInitial: MatchRoom | null;
  profile: UserProfile;
  onRecordResult: (payload: {
    opponentName: string;
    opponentId: string | null;
    opponentRating: number;
    mode: GameMode;
    result: 'WIN' | 'LOSS' | 'DRAW';
    endReason: EndReason;
    playerScore: number;
    opponentScore: number;
    turns: number;
    durationSeconds: number;
  }) => number | null;
  onExitToMenu: () => void;
  onPlayAgain: (mode: GameMode) => void;
}) {
  const modeMeta = GAME_MODE_META[mode];
  const localPlayerColor: PieceColor = onlineRoomInitial
    ? onlineRoomInitial.whiteUserId === profile.userId ? 'WHITE' : 'BLACK'
    : 'WHITE';

  const [onlineRoom, setOnlineRoom] = useState<MatchRoom | null>(onlineRoomInitial);
  const [gameState, setGameState] = useState<GameState>(() =>
    onlineRoomInitial ? roomToGameState(onlineRoomInitial) : createInitialState()
  );
  const [perspective, setPerspective] = useState<PieceColor>(localPlayerColor);
  const [armedType, setArmedType] = useState<PieceType | null>(null);
  const [pendingPurchase, setPendingPurchase] = useState<PurchasePlacement | null>(null);
  const [selectedSquare, setSelectedSquare] = useState<Square | null>(null);
  const [legalTargets, setLegalTargets] = useState<Square[]>([]);
  const [placementTargets, setPlacementTargets] = useState<Square[]>([]);
  const [promotionPrompt, setPromotionPrompt] = useState<{ from: Square; to: Square } | null>(null);
  const [statusBanner, setStatusBanner] = useState<string>(
    mode === 'LOCAL'
      ? 'White to move · 5 Liquidity ready'
      : modeMeta.isOnline && onlineRoomInitial?.status === 'WAITING'
        ? 'Waiting for opponent…'
        : 'Your turn · Buy a piece or move'
  );
  const [errorBanner, setErrorBanner] = useState<string | null>(null);
  const [aiThinking, setAiThinking] = useState(false);
  const [liquidityPulse, setLiquidityPulse] = useState(false);
  const [showMoveLog, setShowMoveLog] = useState(false);
  const [showResign, setShowResign] = useState(false);
  const [ratingDelta, setRatingDelta] = useState<number | null>(null);

  const antiCheatRef = useRef(new AntiCheatGuard());
  const [securityLevel, setSecurityLevel] = useState<SecurityViolationLevel>('CLEAN');
  const [securityEvents, setSecurityEvents] = useState<SecurityEvent[]>([]);
  const [rejectedCount, setRejectedCount] = useState(0);
  const recordedRef = useRef(false);
  const gameStateRef = useRef(gameState);
  gameStateRef.current = gameState;
  const onlineRoomRef = useRef(onlineRoom);
  onlineRoomRef.current = onlineRoom;
  const aiTimerRef = useRef<number | null>(null);

  useEffect(() => {
    return () => {
      if (aiTimerRef.current !== null) window.clearTimeout(aiTimerRef.current);
    };
  }, []);

  const opponentMeta = useMemo(() => {
    if (onlineRoom) {
      return localPlayerColor === 'WHITE'
        ? {
            name: onlineRoom.blackDisplayName || 'Waiting…',
            id: onlineRoom.blackUserId || null,
            rating: onlineRoom.blackRating || 1200,
          }
        : {
            name: onlineRoom.whiteDisplayName,
            id: onlineRoom.whiteUserId,
            rating: onlineRoom.whiteRating || 1200,
          };
    }
    if (modeMeta.aiDifficulty) {
      const m = AI_DIFFICULTY_META[modeMeta.aiDifficulty];
      return { name: m.botName, id: null, rating: m.elo };
    }
    return { name: 'Player 2 (Black)', id: null, rating: 1200 };
  }, [onlineRoom, localPlayerColor, modeMeta.aiDifficulty]);

  const syncSecurity = () => {
    setSecurityLevel(antiCheatRef.current.statusLevel);
    setSecurityEvents(antiCheatRef.current.auditLog);
    setRejectedCount(antiCheatRef.current.rejectedAttempts);
  };

  const recordMatchOnce = (finished: GameState) => {
    if (recordedRef.current || !isFinished(finished)) return;
    recordedRef.current = true;
    const result: 'WIN' | 'LOSS' | 'DRAW' =
      finished.winner === 'DRAW'
        ? 'DRAW'
        : finished.winner === localPlayerColor
          ? 'WIN'
          : 'LOSS';
    const delta = onRecordResult({
      opponentName: opponentMeta.name,
      opponentId: opponentMeta.id,
      opponentRating: opponentMeta.rating,
      mode,
      result,
      endReason: finished.endReason,
      playerScore: getMaterialScore(finished.board, localPlayerColor),
      opponentScore: getMaterialScore(finished.board, oppositeColor(localPlayerColor)),
      turns: finished.sequenceNumber,
      durationSeconds: Math.max(0, Math.min(900, RoyalemateConfig.MATCH_DURATION_SECONDS - finished.remainingSeconds)),
    });
    if (delta !== null) setRatingDelta(delta);
  };

  // Online room sync
  useEffect(() => {
    if (!onlineRoomInitial) return;
    return subscribeRoom(onlineRoomInitial.id, (updated) => {
      if (!updated) return;
      setOnlineRoom(updated);
      const cur = gameStateRef.current;
      if (updated.sequenceNumber > cur.sequenceNumber || updated.status !== onlineRoomRef.current?.status) {
        const synced = roomToGameState(updated, cur.moveHistory);
        setGameState(synced);
        setSelectedSquare(null);
        setLegalTargets([]);
        setArmedType(null);
        setPendingPurchase(null);
        setPlacementTargets([]);
        setStatusBanner(
          isFinished(synced)
            ? synced.endReason
            : synced.inCheckColor === localPlayerColor
              ? 'CHECK! Protect your King!'
              : synced.turn === localPlayerColor
                ? 'Your turn'
                : `${opponentMeta.name} is thinking…`
        );
        if (isFinished(synced)) recordMatchOnce(synced);
      }
    });
  }, [onlineRoomInitial?.id]);

  // Shared 15-minute match timer
  useEffect(() => {
    const interval = window.setInterval(() => {
      setGameState((prev) => {
        if (isFinished(prev)) return prev;
        if (modeMeta.isOnline && onlineRoom && onlineRoom.status !== 'ACTIVE') return prev;
        const nextSec = Math.max(0, prev.remainingSeconds - 1);
        if (nextSec === 0) {
          const finished = resolveTimerExpiration(prev);
          setArmedType(null);
          setPendingPurchase(null);
          setPlacementTargets([]);
          setSelectedSquare(null);
          setLegalTargets([]);
          setStatusBanner('Time expired! Endgame piece value calculated.');
          if (modeMeta.isOnline && onlineRoom && localPlayerColor === 'WHITE') {
            commitCloudMove(onlineRoom, profile.userId, finished).catch(() => {});
          }
          setTimeout(() => recordMatchOnce(finished), 0);
          return finished;
        }
        return { ...prev, remainingSeconds: nextSec };
      });
    }, 1000);
    return () => window.clearInterval(interval);
  }, [modeMeta.isOnline, onlineRoom?.id, onlineRoom?.status, localPlayerColor, profile.userId]);

  const isLocalTurn =
    !isFinished(gameState) &&
    !aiThinking &&
    (mode === 'LOCAL'
      ? true
      : modeMeta.isOnline
        ? onlineRoom?.status === 'ACTIVE' && gameState.turn === localPlayerColor
        : gameState.turn === 'WHITE');

  const displayState = useMemo<GameState>(() => {
    if (!pendingPurchase) return gameState;
    const active = gameState.turn;
    const cost = PIECE_META[pendingPurchase.type].cost ?? 0;
    const previewBoard = withPiece(gameState.board, pendingPurchase.square, {
      type: pendingPurchase.type,
      color: active,
    });
    const nextLiq = Math.max(0, liquidityOf(gameState, active) - cost);
    return withLiquidity(
      { ...gameState, board: previewBoard, lastPurchasedSquare: pendingPurchase.square },
      active,
      nextLiq
    );
  }, [gameState, pendingPurchase]);

  const commitTurn = (baseState: GameState, action: TurnAction) => {
    const activeColor = baseState.turn;
    const outcome = validateAndApplyAction(baseState, action, activeColor, baseState.sequenceNumber);
    if (!outcome.accepted) {
      antiCheatRef.current.recordRejected(baseState.sequenceNumber, outcome.violationCode, outcome.reason);
      setErrorBanner(outcome.reason);
      triggerFeedback('error', profile.soundEnabled, profile.hapticsEnabled);
      syncSecurity();
      return;
    }

    const next = outcome.newState;
    antiCheatRef.current.recordValid(next.sequenceNumber, outcome.record.notation);
    syncSecurity();
    setGameState(next);
    setSelectedSquare(null);
    setLegalTargets([]);
    setArmedType(null);
    setPendingPurchase(null);
    setPlacementTargets([]);
    setPromotionPrompt(null);
    setErrorBanner(null);

    if (next.endReason === 'CHECKMATE') {
      triggerFeedback('checkmate', profile.soundEnabled, profile.hapticsEnabled);
    } else if (next.inCheckColor) {
      triggerFeedback('check', profile.soundEnabled, profile.hapticsEnabled);
    } else if (outcome.record.capturedType) {
      triggerFeedback('capture', profile.soundEnabled, profile.hapticsEnabled);
    } else if (action.purchase) {
      triggerFeedback('purchase', profile.soundEnabled, profile.hapticsEnabled);
    } else {
      triggerFeedback('move', profile.soundEnabled, profile.hapticsEnabled);
    }

    if (mode === 'LOCAL' && profile.autoFlipLocal && !isFinished(next)) {
      setPerspective(next.turn);
    }

    setStatusBanner(
      next.endReason === 'CHECKMATE'
        ? `CHECKMATE! ${activeColor} wins!`
        : next.endReason === 'STALEMATE'
          ? 'Stalemate Draw'
          : next.inCheckColor
            ? `CHECK on ${next.inCheckColor}'s King!`
            : '+1 Liquidity to both players'
    );

    setLiquidityPulse(true);
    window.setTimeout(() => setLiquidityPulse(false), 850);

    if (modeMeta.isOnline && onlineRoom) {
      commitCloudMove(onlineRoom, profile.userId, next).catch((e) => {
        setErrorBanner(e instanceof Error ? e.message : 'Move sync failed.');
      });
    }

    if (isFinished(next)) {
      recordMatchOnce(next);
    } else if (modeMeta.isAi && next.turn === 'BLACK' && modeMeta.aiDifficulty) {
      const diff = modeMeta.aiDifficulty;
      setAiThinking(true);
      setStatusBanner(`${opponentMeta.name} is thinking…`);
      if (aiTimerRef.current !== null) window.clearTimeout(aiTimerRef.current);
      aiTimerRef.current = window.setTimeout(() => {
        aiTimerRef.current = null;
        const chosen = chooseBestAction(next, 'BLACK', diff);
        setAiThinking(false);
        if (chosen) {
          commitTurn(next, chosen);
        } else {
          const fallback: GameState = isKingInCheck(next.board, 'BLACK')
            ? { ...next, winner: 'WHITE', endReason: 'CHECKMATE' }
            : { ...next, winner: 'DRAW', endReason: 'STALEMATE' };
          setGameState(fallback);
          recordMatchOnce(fallback);
        }
      }, 420);
    }
  };

  const handleSelectPurchaseType = (type: PieceType) => {
    if (!isLocalTurn) return;
    setErrorBanner(null);
    if (pendingPurchase) {
      setErrorBanner('Only 1 piece can be purchased per turn. Move or undo first.');
      antiCheatRef.current.recordRejected(gameState.sequenceNumber, 'MULTI_PURCHASE_BLOCKED', 'Max 1 purchase per turn');
      triggerFeedback('error', profile.soundEnabled, profile.hapticsEnabled);
      syncSecurity();
      return;
    }
    if (armedType === type) {
      setArmedType(null);
      setPlacementTargets([]);
      return;
    }
    const err = validatePurchase(gameState, gameState.turn, type, null);
    if (err) {
      setErrorBanner(err);
      antiCheatRef.current.recordRejected(gameState.sequenceNumber, 'PURCHASE_REJECTED', err);
      triggerFeedback('error', profile.soundEnabled, profile.hapticsEnabled);
      syncSecurity();
      return;
    }
    setArmedType(type);
    setPlacementTargets(getValidPlacementSquares(gameState.board, gameState.turn));
    setSelectedSquare(null);
    setLegalTargets([]);
    setStatusBanner(`Tap a glowing rank-1 square to place your ${PIECE_META[type].displayName}`);
  };

  const cancelPurchase = () => {
    setArmedType(null);
    setPendingPurchase(null);
    setPlacementTargets([]);
    setSelectedSquare(null);
    setLegalTargets([]);
    setStatusBanner('Purchase cancelled · Choose a piece or move');
  };

  const handleSquareTap = (sq: Square) => {
    if (!isLocalTurn) return;
    setErrorBanner(null);
    const activeColor = gameState.turn;

    if (armedType) {
      if (placementTargets.some((t) => sqEqual(t, sq))) {
        const err = validatePurchase(gameState, activeColor, armedType, sq);
        if (err) {
          setErrorBanner(err);
          triggerFeedback('error', profile.soundEnabled, profile.hapticsEnabled);
          return;
        }
        const previewBoard = withPiece(gameState.board, sq, { type: armedType, color: activeColor });
        const targets = getLegalTargetsFrom(previewBoard, sq);
        setArmedType(null);
        setPlacementTargets([]);
        setPendingPurchase({ type: armedType, square: sq });
        setSelectedSquare(targets.length > 0 ? sq : null);
        setLegalTargets(targets);
        triggerFeedback('purchase', profile.soundEnabled, profile.hapticsEnabled);
        setStatusBanner(`${PIECE_META[armedType].displayName} placed on ${toAlgebraic(sq)} · Now move any piece`);
        return;
      } else {
        setArmedType(null);
        setPlacementTargets([]);
      }
    }

    const workingBoard = pendingPurchase
      ? withPiece(gameState.board, pendingPurchase.square, { type: pendingPurchase.type, color: activeColor })
      : gameState.board;

    if (selectedSquare && legalTargets.some((t) => sqEqual(t, sq))) {
      const movingPiece = workingBoard[selectedSquare.row * 8 + selectedSquare.col];
      if (movingPiece && isPromotionSquare(activeColor, movingPiece.type, sq)) {
        const avail = getAvailablePromotionTypes(workingBoard, activeColor);
        if (avail.length === 0) {
          setErrorBanner('No legal promotion types available (all limits reached).');
          return;
        }
        setPromotionPrompt({ from: selectedSquare, to: sq });
        return;
      }
      commitTurn(gameState, { purchase: pendingPurchase, move: { from: selectedSquare, to: sq } });
      return;
    }

    const tapped = workingBoard[sq.row * 8 + sq.col];
    if (tapped && tapped.color === activeColor) {
      const legal = getLegalTargetsFrom(workingBoard, sq);
      setSelectedSquare(sq);
      setLegalTargets(legal);
      setStatusBanner(
        legal.length === 0
          ? gameState.inCheckColor === activeColor
            ? 'King in CHECK — pick a piece that defends or escapes!'
            : `No legal moves for ${PIECE_META[tapped.type].displayName}.`
          : `${PIECE_META[tapped.type].displayName} on ${toAlgebraic(sq)} selected`
      );
    } else {
      setSelectedSquare(null);
      setLegalTargets([]);
    }
  };

  const handleResign = () => {
    setShowResign(false);
    const resignColor = mode === 'LOCAL' ? gameState.turn : localPlayerColor;
    const ended = resignMatchState(gameState, resignColor);
    setGameState(ended);
    setArmedType(null);
    setPendingPurchase(null);
    setPlacementTargets([]);
    setSelectedSquare(null);
    setLegalTargets([]);
    setStatusBanner(`${resignColor} resigned`);
    if (modeMeta.isOnline && onlineRoom) {
      commitCloudMove(onlineRoom, profile.userId, ended).catch(() => {});
    }
    recordMatchOnce(ended);
  };

  const topColor = oppositeColor(perspective);
  const bottomColor = perspective;
  const topName = mode === 'LOCAL'
    ? topColor === 'BLACK' ? 'Player 2 (Black)' : 'Player 1 (White)'
    : topColor === localPlayerColor ? profile.displayName : opponentMeta.name;
  const bottomName = mode === 'LOCAL'
    ? bottomColor === 'WHITE' ? 'Player 1 (White)' : 'Player 2 (Black)'
    : bottomColor === localPlayerColor ? profile.displayName : opponentMeta.name;

  const mins = String(Math.floor(displayState.remainingSeconds / 60)).padStart(2, '0');
  const secs = String(displayState.remainingSeconds % 60).padStart(2, '0');
  const timerUrgent = displayState.remainingSeconds <= 120;

  const activeColor = gameState.turn;
  const activeLiquidity = liquidityOf(displayState, activeColor);
  const activeTotal = getTotalActiveCount(displayState.board, activeColor);

  const bannerColor = displayState.inCheckColor
    ? '#F43F5E'
    : errorBanner
      ? '#FBBF24'
      : liquidityPulse
        ? '#38BDF8'
        : '#E2B95F';
  const bannerText = errorBanner
    ? errorBanner
    : displayState.inCheckColor && !isFinished(displayState)
      ? `⚠ CHECK on ${displayState.inCheckColor} King! You must protect your King.`
      : statusBanner;

  const legalTargetKeys = useMemo(() => new Set(legalTargets.map(sqKey)), [legalTargets]);
  const placementTargetKeys = useMemo(() => new Set(placementTargets.map(sqKey)), [placementTargets]);

  const promoWorkingBoard = pendingPurchase
    ? withPiece(gameState.board, pendingPurchase.square, { type: pendingPurchase.type, color: gameState.turn })
    : gameState.board;

  return (
    <div className="gameplay-main">
      {/* Top Bar */}
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
          <button
            type="button"
            className="icon-btn"
            onClick={() => (isFinished(gameState) ? onExitToMenu() : setShowResign(true))}
            aria-label="Back"
          >
            <ArrowLeft size={21} />
          </button>
          <div
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: 6,
              padding: '6px 10px',
              borderRadius: 10,
              background: timerUrgent ? 'rgba(244,63,94,0.22)' : 'var(--sapphire)',
              border: `1.2px solid ${timerUrgent ? 'var(--crimson)' : 'rgba(226,185,95,0.5)'}`,
              fontWeight: 700,
              fontSize: 15,
              fontVariantNumeric: 'tabular-nums',
              color: timerUrgent ? 'var(--crimson)' : 'var(--ivory)',
            }}
          >
            <Timer size={16} color={timerUrgent ? '#F43F5E' : '#F6DE9C'} />
            <span>{mins}:{secs}</span>
          </div>
        </div>
        <div style={{ display: 'flex', alignItems: 'center' }}>
          <button
            type="button"
            className="icon-btn"
            onClick={() => setPerspective((p) => oppositeColor(p))}
            aria-label="Flip board"
          >
            <RotateCw size={19} color="#B4BED4" />
          </button>
          <button
            type="button"
            className="icon-btn"
            onClick={() => setShowMoveLog(true)}
            aria-label="Move log and security"
          >
            {securityLevel === 'CLEAN' ? <History size={19} color="#F6DE9C" /> : <Shield size={19} color="#FBBF24" />}
          </button>
          <button
            type="button"
            className="icon-btn"
            disabled={isFinished(gameState)}
            onClick={() => setShowResign(true)}
            aria-label="Resign"
          >
            <Flag size={19} color="#F43F5E" />
          </button>
        </div>
      </div>

      {/* Opponent HUD */}
      <PlayerHudStrip
        name={topName}
        color={topColor}
        isActiveTurn={displayState.turn === topColor && !isFinished(displayState)}
        liquidity={liquidityOf(displayState, topColor)}
        score={getMaterialScore(displayState.board, topColor)}
        activeCount={getTotalActiveCount(displayState.board, topColor)}
        inCheck={displayState.inCheckColor === topColor}
      />

      {/* Status / Alert Banner */}
      <div
        style={{
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          gap: 8,
          padding: '7px 12px',
          borderRadius: 10,
          background: `${bannerColor}26`,
          border: `1px solid ${bannerColor}75`,
          fontSize: 13,
          fontWeight: 600,
          color: 'var(--ivory)',
        }}
      >
        <span style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{bannerText}</span>
        {onlineRoom ? (
          <span style={{ fontSize: 11, color: 'var(--champagne)', flexShrink: 0 }}>#{onlineRoom.roomCode}</span>
        ) : liquidityPulse ? (
          <span style={{ fontSize: 13, color: 'var(--cyan)', fontWeight: 800, flexShrink: 0 }}>+1</span>
        ) : null}
      </div>

      {/* Interactive 8x8 Chessboard */}
      <ChessBoard
        state={displayState}
        perspective={perspective}
        selectedSquare={selectedSquare}
        legalTargetKeys={legalTargetKeys}
        placementTargetKeys={placementTargetKeys}
        pendingPurchaseType={armedType}
        boardTheme={profile.boardTheme}
        showHints={profile.showHints}
        showCoordinates={profile.showCoordinates}
        enabled={isLocalTurn}
        onSquareTapped={handleSquareTap}
      />

      {/* Player HUD */}
      <PlayerHudStrip
        name={bottomName}
        color={bottomColor}
        isActiveTurn={displayState.turn === bottomColor && !isFinished(displayState)}
        liquidity={liquidityOf(displayState, bottomColor)}
        score={getMaterialScore(displayState.board, bottomColor)}
        activeCount={getTotalActiveCount(displayState.board, bottomColor)}
        inCheck={displayState.inCheckColor === bottomColor}
      />

      {/* Piece Purchase Arsenal Bar */}
      <div className="royal-card" style={{ padding: '8px', borderColor: 'rgba(226,185,95,0.35)' }}>
        <div
          style={{
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            padding: '0 4px 6px',
            fontSize: 11,
          }}
        >
          <span style={{ display: 'inline-flex', alignItems: 'center', gap: 4, color: 'var(--champagne)', fontWeight: 700, letterSpacing: 0.8 }}>
            <Droplets size={13} color="#38BDF8" fill="#38BDF8" />
            BUY PIECE ({activeLiquidity}/{RoyalemateConfig.MAX_LIQUIDITY})
          </span>
          {pendingPurchase ? (
            <button
              type="button"
              onClick={cancelPurchase}
              style={{
                border: 'none',
                background: 'transparent',
                color: 'var(--amber)',
                fontWeight: 700,
                fontSize: 11,
                display: 'inline-flex',
                alignItems: 'center',
                gap: 4,
                cursor: 'pointer',
              }}
            >
              <Undo2 size={13} /> Undo Buy
            </button>
          ) : (
            <span style={{ color: 'var(--muted)' }}>Optional · Max 1/turn</span>
          )}
        </div>

        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(5, 1fr)', gap: 5 }}>
          {PURCHASABLE_ORDER.map((type) => {
            const meta = PIECE_META[type];
            const cost = meta.cost ?? 0;
            const owned = getActiveCount(displayState.board, activeColor, type);
            const atLimit = owned >= meta.maxLimit || activeTotal >= RoyalemateConfig.MAX_ACTIVE_PIECES_PER_PLAYER;
            const affordable = activeLiquidity >= cost && !atLimit && !pendingPurchase;
            const selected = armedType === type;
            return (
              <button
                key={type}
                type="button"
                disabled={!isLocalTurn}
                onClick={() => handleSelectPurchaseType(type)}
                style={{
                  height: 76,
                  borderRadius: 10,
                  padding: '5px 2px 4px',
                  display: 'flex',
                  flexDirection: 'column',
                  alignItems: 'center',
                  justifyContent: 'space-between',
                  cursor: isLocalTurn ? 'pointer' : 'not-allowed',
                  background: selected
                    ? 'rgba(56,189,248,0.24)'
                    : affordable
                      ? 'var(--sapphire-elevated)'
                      : 'rgba(7,11,22,0.68)',
                  border: selected
                    ? '1.8px solid var(--cyan)'
                    : affordable
                      ? '1px solid rgba(226,185,95,0.45)'
                      : '1px solid rgba(43,65,115,0.4)',
                  touchAction: 'manipulation',
                }}
              >
                <img
                  className="piece-sprite-ui"
                  src={getPieceImageUrl(type, activeColor)}
                  alt=""
                  aria-hidden="true"
                  draggable={false}
                  style={{
                    width: 38,
                    height: 38,
                    opacity: affordable || selected ? 1 : 0.38,
                    filter: selected
                      ? 'drop-shadow(0 0 6px rgba(56,189,248,0.9)) drop-shadow(0 2px 3px rgba(0,0,0,0.45))'
                      : affordable
                        ? 'drop-shadow(0 2px 3px rgba(0,0,0,0.5))'
                        : 'grayscale(0.75)',
                  }}
                />
                <span
                  style={{
                    fontSize: 11,
                    fontWeight: 800,
                    color: affordable || selected ? 'var(--cyan)' : 'var(--muted)',
                  }}
                >
                  {cost}L
                </span>
                <span
                  style={{
                    fontSize: 9,
                    color: atLimit ? 'var(--crimson)' : 'rgba(180,190,212,0.8)',
                  }}
                >
                  {owned}/{meta.maxLimit}
                </span>
              </button>
            );
          })}
        </div>
      </div>

      {/* Pending purchase hint strip */}
      {(pendingPurchase || armedType) && (
        <div
          style={{
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            gap: 8,
            padding: '8px 12px',
            borderRadius: 10,
            background: 'rgba(56,189,248,0.14)',
            border: '1px solid rgba(56,189,248,0.5)',
            fontSize: 12,
          }}
        >
          <span>
            {pendingPurchase
              ? `Placed ${PIECE_META[pendingPurchase.type].displayName} on ${toAlgebraic(pendingPurchase.square)} · Move any piece to finish turn.`
              : `Tap any glowing empty square on your 1st rank to place ${armedType ? PIECE_META[armedType].displayName : ''}.`}
          </span>
          <button
            type="button"
            onClick={cancelPurchase}
            style={{
              border: 'none',
              background: 'transparent',
              color: 'var(--champagne)',
              fontWeight: 700,
              cursor: 'pointer',
              flexShrink: 0,
            }}
          >
            Cancel
          </button>
        </div>
      )}

      {/* Footer */}
      <div
        style={{
          display: 'flex',
          justifyContent: 'space-between',
          fontSize: 11,
          color: 'var(--muted)',
          padding: '2px 4px',
        }}
      >
        <span>{modeMeta.displayName} · Seq #{gameState.sequenceNumber}</span>
        <span style={{ color: securityLevel === 'CLEAN' ? 'var(--emerald)' : 'var(--amber)' }}>
          🛡 {SECURITY_LEVEL_LABELS[securityLevel]}
        </span>
      </div>

      {promotionPrompt && (
        <PromotionDialog
          board={promoWorkingBoard}
          color={gameState.turn}
          onSelect={(type) => {
            const { from, to } = promotionPrompt;
            setPromotionPrompt(null);
            commitTurn(gameState, { purchase: pendingPurchase, move: { from, to, promotion: type } });
          }}
          onDismiss={() => setPromotionPrompt(null)}
        />
      )}

      {isFinished(gameState) && (
        <MatchResultDialog
          state={gameState}
          mode={mode}
          localPlayerColor={localPlayerColor}
          ratingDelta={ratingDelta}
          onExit={onExitToMenu}
          onPlayAgain={() => onPlayAgain(mode)}
        />
      )}

      {showResign && <ResignDialog onConfirm={handleResign} onCancel={() => setShowResign(false)} />}

      {showMoveLog && (
        <MoveAndSecurityDialog
          moves={gameState.moveHistory}
          events={securityEvents}
          securityLevel={securityLevel}
          rejectedCount={rejectedCount}
          onDismiss={() => setShowMoveLog(false)}
        />
      )}
    </div>
  );
}

function PlayerHudStrip({
  name,
  color,
  isActiveTurn,
  liquidity,
  score,
  activeCount,
  inCheck,
}: {
  name: string;
  color: PieceColor;
  isActiveTurn: boolean;
  liquidity: number;
  score: number;
  activeCount: number;
  inCheck: boolean;
}) {
  return (
    <div
      style={{
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'space-between',
        gap: 8,
        padding: '7px 10px',
        borderRadius: 12,
        background: isActiveTurn ? 'var(--sapphire-elevated)' : 'rgba(21,34,66,0.85)',
        border: `${inCheck || isActiveTurn ? '1.5px' : '1px'} solid ${
          inCheck ? 'var(--crimson)' : isActiveTurn ? 'var(--gold)' : 'var(--indigo-border)'
        }`,
      }}
    >
      <div style={{ display: 'flex', alignItems: 'center', gap: 8, minWidth: 0 }}>
        <div
          style={{
            width: 34,
            height: 34,
            borderRadius: 8,
            background: color === 'WHITE' ? 'rgba(226,185,95,0.16)' : 'rgba(14,21,40,0.9)',
            border: color === 'WHITE' ? '1px solid rgba(226,185,95,0.42)' : '1px solid rgba(148,163,184,0.35)',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            flexShrink: 0,
            padding: 2,
          }}
        >
          <img
            className="piece-sprite-ui"
            src={getPieceImageUrl('KING', color)}
            alt=""
            aria-hidden="true"
            draggable={false}
            style={{
              width: 28,
              height: 28,
              filter: 'drop-shadow(0 2px 3px rgba(0,0,0,0.48))',
            }}
          />
        </div>
        <div style={{ minWidth: 0 }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
            <span
              style={{
                fontWeight: 700,
                fontSize: 13,
                color: 'var(--ivory)',
                overflow: 'hidden',
                textOverflow: 'ellipsis',
                whiteSpace: 'nowrap',
              }}
            >
              {name}
            </span>
            {inCheck && <span style={{ fontSize: 10, fontWeight: 800, color: 'var(--crimson)' }}>CHECK</span>}
          </div>
          <div style={{ fontSize: 11, color: 'var(--silver)' }}>
            Score {score} · {activeCount}/16 pcs
          </div>
        </div>
      </div>
      <LiquidityBar amount={liquidity} compact />
    </div>
  );
}
