import React from 'react';
import {
  Bot,
  Clock,
  Droplets,
  History,
  KeyRound,
  Settings,
  Shield,
  Trophy,
  Users,
  Zap,
  BarChart3,
  ChevronRight,
} from 'lucide-react';
import { Cloud, CloudOff } from 'lucide-react';
import { rankTierForRating } from '../game/models';
import type { UserProfile } from '../data/types';
import { AccountAvatar, GoldButton, RoyalCard, RoyalEmblem } from '../components/RoyalComponents';

export function MainMenuScreen({
  profile,
  isSignedInCloud,
  profileSyncing,
  onOpenProfile,
  onQuickPlayAi,
  onOpenModes,
  onOpenOnlineQuick,
  onOpenPrivateRoom,
  onOpenRanked,
  onOpenLeaderboard,
  onOpenTournaments,
  onOpenHistory,
  onOpenSettings,
}: {
  profile: UserProfile;
  isSignedInCloud: boolean;
  profileSyncing: boolean;
  onOpenProfile: () => void;
  onQuickPlayAi: () => void;
  onOpenModes: () => void;
  onOpenOnlineQuick: () => void;
  onOpenPrivateRoom: () => void;
  onOpenRanked: () => void;
  onOpenLeaderboard: () => void;
  onOpenTournaments: () => void;
  onOpenHistory: () => void;
  onOpenSettings: () => void;
}) {
  const tier = rankTierForRating(profile.rating);

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
      {/* Top Bar */}
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 8 }}>
        <button
          type="button"
          onClick={onOpenProfile}
          style={{
            display: 'flex',
            alignItems: 'center',
            gap: 10,
            background: 'transparent',
            border: 'none',
            padding: 0,
            cursor: 'pointer',
            textAlign: 'left',
            minWidth: 0,
          }}
        >
          <AccountAvatar
            photoUrl={isSignedInCloud ? profile.photoUrl : null}
            tierId={tier.id}
            displayName={profile.displayName}
            size={42}
            borderColor={isSignedInCloud ? 'var(--emerald)' : 'rgba(226,185,95,0.55)'}
          />
          <div style={{ minWidth: 0 }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
              <span
                style={{
                  fontWeight: 700,
                  fontSize: 15,
                  color: 'var(--ivory)',
                  whiteSpace: 'nowrap',
                  overflow: 'hidden',
                  textOverflow: 'ellipsis',
                  maxWidth: 150,
                }}
              >
                {profileSyncing ? 'Syncing…' : profile.displayName}
              </span>
              <span
                style={{
                  display: 'inline-flex',
                  alignItems: 'center',
                  gap: 3,
                  fontSize: 10,
                  fontWeight: 700,
                  padding: '2px 6px',
                  borderRadius: 999,
                  background: isSignedInCloud ? 'rgba(52,211,153,0.16)' : 'rgba(148,163,184,0.16)',
                  color: isSignedInCloud ? 'var(--emerald)' : 'var(--silver)',
                  border: `1px solid ${isSignedInCloud ? 'rgba(52,211,153,0.4)' : 'rgba(148,163,184,0.3)'}`,
                }}
              >
                {isSignedInCloud ? <Cloud size={10} /> : <CloudOff size={10} />}
                {isSignedInCloud ? 'Cloud' : 'Guest'}
              </span>
            </div>
            <div style={{ fontSize: 12, color: 'var(--gold)', fontWeight: 600 }}>
              {tier.displayName} · {profile.rating} Elo
            </div>
          </div>
        </button>
        <button type="button" className="icon-btn" onClick={onOpenSettings} aria-label="Settings">
          <Settings size={21} />
        </button>
      </div>

      {/* Hero Royal Banner */}
      <div
        style={{
          borderRadius: 22,
          border: '1.2px solid rgba(226,185,95,0.45)',
          background: 'linear-gradient(135deg, #1A2A56 0%, #0E1730 55%, #1E172E 100%)',
          padding: 18,
          display: 'flex',
          alignItems: 'center',
          gap: 16,
        }}
      >
        <RoyalEmblem size={88} />
        <div style={{ flex: 1, minWidth: 0 }}>
          <h1
            className="font-display"
            style={{ margin: 0, fontSize: 'clamp(20px, 5.8vw, 26px)', color: 'var(--champagne)' }}
          >
            ROYALEMATE
          </h1>
          <p style={{ margin: '2px 0 10px', fontSize: 13, color: 'var(--silver)' }}>
            Think Strategically. Rule Royally.
          </p>
          <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
            <MiniStatChip label="W" value={profile.wins} color="var(--emerald)" bg="rgba(52,211,153,0.14)" />
            <MiniStatChip label="L" value={profile.losses} color="#FB7185" bg="rgba(244,63,94,0.14)" />
            <MiniStatChip label="D" value={profile.draws} color="var(--cyan)" bg="rgba(56,189,248,0.14)" />
          </div>
        </div>
      </div>

      {/* Primary Action CTA */}
      <GoldButton onClick={onOpenModes}>PLAY NOW — CHOOSE MODE</GoldButton>

      {/* Rules strip */}
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 8 }}>
        <RulePill Icon={Droplets} label="5→10 Liq" color="var(--cyan)" />
        <RulePill Icon={Clock} label="15:00 Clock" color="var(--champagne)" />
        <RulePill Icon={Shield} label="16 Max" color="var(--emerald)" />
      </div>

      {/* Battle Arenas */}
      <div style={{ fontSize: 11, fontWeight: 700, letterSpacing: 1.4, color: 'var(--gold)', marginTop: 4 }}>
        BATTLE ARENAS
      </div>
      <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 10 }}>
        <MenuTileCard title="vs Royal AI" subtitle="4 difficulty tiers" Icon={Bot} accent="#38BDF8" onClick={onQuickPlayAi} />
        <MenuTileCard title="Online PvP" subtitle="Live quick match" Icon={Users} accent="#34D399" onClick={onOpenOnlineQuick} />
        <MenuTileCard title="Ranked Arena" subtitle="Climb Elo ladder" Icon={Zap} accent="#E2B95F" onClick={onOpenRanked} />
        <MenuTileCard title="Private Room" subtitle="6-char room code" Icon={KeyRound} accent="#F6DE9C" onClick={onOpenPrivateRoom} />
      </div>

      {/* Competitive Hub */}
      <div style={{ fontSize: 11, fontWeight: 700, letterSpacing: 1.4, color: 'var(--gold)', marginTop: 4 }}>
        COMPETITIVE HUB
      </div>
      <RoyalCard style={{ padding: 6 }}>
        <HubRow
          Icon={BarChart3}
          tint="#E2B95F"
          title="Rankings & Leaderboards"
          subtitle="Global Elo standings & seasonal race"
          onClick={onOpenLeaderboard}
        />
        <HubRow
          Icon={Trophy}
          tint="#38BDF8"
          title="Tournaments"
          subtitle="Join brackets & compete for the crown"
          onClick={onOpenTournaments}
        />
        <HubRow
          Icon={History}
          tint="#34D399"
          title="Match History"
          subtitle="Review results, piece scores & rating deltas"
          onClick={onOpenHistory}
        />
      </RoyalCard>
    </div>
  );
}

function MiniStatChip({ label, value, color, bg }: { label: string; value: number; color: string; bg: string }) {
  return (
    <span
      style={{
        display: 'inline-flex',
        alignItems: 'center',
        gap: 4,
        background: bg,
        padding: '3px 8px',
        borderRadius: 8,
        fontSize: 12,
        fontWeight: 700,
      }}
    >
      <span style={{ color }}>{label}</span>
      <span style={{ color: 'var(--ivory)' }}>{value}</span>
    </span>
  );
}

function RulePill({ Icon, label, color }: { Icon: typeof Droplets; label: string; color: string }) {
  return (
    <div
      style={{
        background: 'rgba(21,34,66,0.88)',
        border: `1px solid ${color}44`,
        borderRadius: 10,
        padding: '8px 6px',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        gap: 5,
        fontSize: 12,
        fontWeight: 600,
        color: 'var(--ivory)',
      }}
    >
      <Icon size={14} color={color} />
      <span>{label}</span>
    </div>
  );
}

function MenuTileCard({
  title,
  subtitle,
  Icon,
  accent,
  onClick,
}: {
  title: string;
  subtitle: string;
  Icon: typeof Bot;
  accent: string;
  onClick: () => void;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      style={{
        background: 'rgba(21,34,66,0.94)',
        border: `1px solid ${accent}58`,
        borderRadius: 16,
        padding: 14,
        textAlign: 'left',
        cursor: 'pointer',
        touchAction: 'manipulation',
      }}
    >
      <div
        style={{
          width: 40,
          height: 40,
          borderRadius: 12,
          background: `${accent}26`,
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          marginBottom: 10,
        }}
      >
        <Icon size={21} color={accent} />
      </div>
      <div style={{ fontWeight: 700, fontSize: 15, color: 'var(--ivory)' }}>{title}</div>
      <div style={{ fontSize: 12, color: 'var(--muted)', marginTop: 2 }}>{subtitle}</div>
    </button>
  );
}

function HubRow({
  Icon,
  tint,
  title,
  subtitle,
  onClick,
}: {
  Icon: typeof Trophy;
  tint: string;
  title: string;
  subtitle: string;
  onClick: () => void;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      style={{
        width: '100%',
        border: 'none',
        background: 'transparent',
        display: 'flex',
        alignItems: 'center',
        gap: 12,
        padding: '12px 10px',
        borderRadius: 12,
        cursor: 'pointer',
        textAlign: 'left',
        touchAction: 'manipulation',
      }}
    >
      <div
        style={{
          width: 40,
          height: 40,
          borderRadius: 10,
          background: 'var(--sapphire-elevated)',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          flexShrink: 0,
        }}
      >
        <Icon size={20} color={tint} />
      </div>
      <div style={{ flex: 1 }}>
        <div style={{ fontWeight: 700, fontSize: 14, color: 'var(--ivory)' }}>{title}</div>
        <div style={{ fontSize: 12, color: 'var(--silver)' }}>{subtitle}</div>
      </div>
      <ChevronRight size={20} color="#E2B95F" />
    </button>
  );
}
