import React, { useState } from 'react';
import { Bot, KeyRound, Users, UserPlus, Zap } from 'lucide-react';
import { AI_DIFFICULTY_META, type AiDifficulty, type GameMode } from '../game/models';
import { GoldButton, RoyalCard, SectionHeader } from '../components/RoyalComponents';

export function GameModeScreen({
  onStartOfflineMatch,
  onStartOnlineMatchmaking,
}: {
  onStartOfflineMatch: (mode: GameMode) => void;
  onStartOnlineMatchmaking: (mode: 'QUICK' | 'RANKED' | 'PRIVATE') => void;
}) {
  const [selectedAi, setSelectedAi] = useState<AiDifficulty>('INTERMEDIATE');
  const aiMeta = AI_DIFFICULTY_META[selectedAi];

  const handleStartAi = () => {
    const map: Record<AiDifficulty, GameMode> = {
      BEGINNER: 'AI_BEGINNER',
      INTERMEDIATE: 'AI_INTERMEDIATE',
      ADVANCED: 'AI_ADVANCED',
      EXPERT: 'AI_EXPERT',
    };
    onStartOfflineMatch(map[selectedAi]);
  };

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
      <SectionHeader
        title="Game Modes"
        subtitle="Master the 8×8 Liquidity battlefield across AI & online arenas."
      />

      <RoyalCard style={{ padding: 16, display: 'flex', flexDirection: 'column', gap: 12 }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
          <Bot size={26} color="#38BDF8" />
          <div>
            <div style={{ fontWeight: 700, fontSize: 17, color: 'var(--ivory)' }}>Player vs Royal AI</div>
            <div style={{ fontSize: 12, color: 'var(--silver)' }}>
              Strategic purchasing, check safety & endgame clock awareness
            </div>
          </div>
        </div>

        <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 8 }}>
          {(['BEGINNER', 'INTERMEDIATE', 'ADVANCED', 'EXPERT'] as AiDifficulty[]).map((diff) => {
            const active = selectedAi === diff;
            return (
              <button
                key={diff}
                type="button"
                onClick={() => setSelectedAi(diff)}
                style={{
                  height: 48,
                  borderRadius: 10,
                  background: active ? 'rgba(226,185,95,0.22)' : 'var(--sapphire-elevated)',
                  border: active ? '1.5px solid var(--gold)' : '1px solid transparent',
                  color: active ? 'var(--champagne)' : 'var(--silver)',
                  fontWeight: active ? 700 : 500,
                  fontSize: 14,
                  cursor: 'pointer',
                  touchAction: 'manipulation',
                }}
              >
                {diff === 'INTERMEDIATE' ? 'Intermed.' : AI_DIFFICULTY_META[diff].label}
              </button>
            );
          })}
        </div>

        <div style={{ fontSize: 13, color: 'var(--champagne)' }}>{aiMeta.subtitle}</div>
        <GoldButton onClick={handleStartAi}>PLAY VS {aiMeta.label.toUpperCase()} AI</GoldButton>
      </RoyalCard>

      <ModeCard
        Icon={UserPlus}
        accent="#F6DE9C"
        title="Local Duel (Pass & Play)"
        subtitle="Two players on one phone with automatic board flip."
        cta="Start"
        onClick={() => onStartOfflineMatch('LOCAL')}
      />
      <ModeCard
        Icon={Users}
        accent="#34D399"
        title="Online Quick Match"
        subtitle="Real-time multiplayer rooms against live players."
        cta="Find"
        onClick={() => onStartOnlineMatchmaking('QUICK')}
      />
      <ModeCard
        Icon={Zap}
        accent="#E2B95F"
        title="Ranked Arena"
        subtitle="Official Elo stakes & seasonal tier progression."
        cta="Queue"
        onClick={() => onStartOnlineMatchmaking('RANKED')}
      />
      <ModeCard
        Icon={KeyRound}
        accent="#38BDF8"
        title="Private Room"
        subtitle="Create a 6-character code or join a friend's table."
        cta="Open"
        onClick={() => onStartOnlineMatchmaking('PRIVATE')}
      />
    </div>
  );
}

function ModeCard({
  Icon,
  accent,
  title,
  subtitle,
  cta,
  onClick,
}: {
  Icon: typeof Bot;
  accent: string;
  title: string;
  subtitle: string;
  cta: string;
  onClick: () => void;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      style={{
        width: '100%',
        background: 'rgba(21,34,66,0.94)',
        border: `1px solid ${accent}58`,
        borderRadius: 16,
        padding: 16,
        display: 'flex',
        alignItems: 'center',
        gap: 12,
        textAlign: 'left',
        cursor: 'pointer',
        touchAction: 'manipulation',
      }}
    >
      <div
        style={{
          width: 46,
          height: 46,
          borderRadius: 12,
          background: `${accent}26`,
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          flexShrink: 0,
        }}
      >
        <Icon size={23} color={accent} />
      </div>
      <div style={{ flex: 1 }}>
        <div style={{ fontWeight: 700, fontSize: 15, color: 'var(--ivory)' }}>{title}</div>
        <div style={{ fontSize: 12, color: 'var(--silver)', marginTop: 2 }}>{subtitle}</div>
      </div>
      <span
        style={{
          padding: '6px 12px',
          borderRadius: 10,
          background: `${accent}30`,
          border: `1px solid ${accent}88`,
          color: accent,
          fontWeight: 700,
          fontSize: 13,
          flexShrink: 0,
        }}
      >
        {cta}
      </span>
    </button>
  );
}
