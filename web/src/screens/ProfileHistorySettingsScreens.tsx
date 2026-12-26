import React, { useState } from 'react';
import { ArrowLeft, Cloud, CloudOff, History, LogOut, Pencil, Shield } from 'lucide-react';
import {
  BOARD_PALETTES,
  type BoardThemeOption,
  RANK_TIERS,
  rankTierForRating,
} from '../game/models';
import type { MatchHistoryEntry, UserProfile } from '../data/types';
import { AccountAvatar, GoldButton, RoyalCard, SectionHeader } from '../components/RoyalComponents';

export function ProfileScreen({
  profile,
  cloudReady,
  isSignedInCloud,
  authBusy,
  profileSyncing,
  cloudEmail,
  missingEnvKeys,
  onUpdateName,
  onOpenHistory,
  onOpenSettings,
  onSignIn,
  onSignOut,
}: {
  profile: UserProfile;
  cloudReady: boolean;
  isSignedInCloud: boolean;
  authBusy: boolean;
  profileSyncing: boolean;
  cloudEmail: string | null;
  missingEnvKeys: string[];
  onUpdateName: (name: string) => void;
  onOpenHistory: () => void;
  onOpenSettings: () => void;
  onSignIn: () => void;
  onSignOut: () => void;
}) {
  const [editing, setEditing] = useState(false);
  const [draftName, setDraftName] = useState(profile.displayName);

  const tier = rankTierForRating(profile.rating);
  const nextTier = RANK_TIERS.find((t) => t.minRating > profile.rating);
  const totalGames = Math.max(0, profile.wins + profile.losses + profile.draws);
  const winRate = totalGames > 0 ? Math.round((profile.wins * 100) / totalGames) : 0;
  const seasonPct = ((profile.seasonPoints % 200) / 200) * 100;

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
      <SectionHeader title="Player Profile" subtitle="Think Strategically. Rule Royally." />

      <RoyalCard style={{ padding: 20, display: 'flex', flexDirection: 'column', alignItems: 'center', textAlign: 'center' }}>
        <AccountAvatar
          photoUrl={isSignedInCloud ? profile.photoUrl : null}
          tierId={tier.id}
          displayName={profile.displayName}
          size={82}
          borderColor={isSignedInCloud ? 'var(--emerald)' : 'var(--gold)'}
          borderWidth={2}
        />

        <div
          style={{
            display: 'inline-flex',
            alignItems: 'center',
            gap: 5,
            marginTop: 10,
            padding: '4px 10px',
            borderRadius: 999,
            fontSize: 11,
            fontWeight: 700,
            background: isSignedInCloud ? 'rgba(52,211,153,0.14)' : 'rgba(148,163,184,0.14)',
            color: isSignedInCloud ? 'var(--emerald)' : 'var(--silver)',
            border: `1px solid ${isSignedInCloud ? 'rgba(52,211,153,0.45)' : 'rgba(148,163,184,0.35)'}`,
          }}
        >
          {isSignedInCloud ? <Cloud size={13} /> : <CloudOff size={13} />}
          {profileSyncing
            ? 'Syncing Royalemate Account…'
            : isSignedInCloud
              ? 'Synced with Android Account'
              : 'Guest Mode — Local Only'}
        </div>

        <div style={{ display: 'flex', alignItems: 'center', gap: 6, marginTop: 10 }}>
          <h3 className="font-display" style={{ margin: 0, fontSize: 22, color: 'var(--ivory)' }}>
            {profile.displayName}
          </h3>
          <button
            type="button"
            className="icon-btn"
            style={{ width: 40, height: 40 }}
            disabled={profileSyncing}
            onClick={() => {
              setDraftName(profile.displayName);
              setEditing(true);
            }}
            aria-label="Edit display name"
          >
            <Pencil size={16} color="#E2B95F" />
          </button>
        </div>

        {isSignedInCloud && cloudEmail && (
          <div style={{ fontSize: 12, color: 'var(--silver)', marginBottom: 4 }}>{cloudEmail}</div>
        )}

        <div style={{ fontSize: 15, fontWeight: 600, color: 'var(--gold)' }}>
          {tier.displayName} Tier · {profile.rating} Elo
        </div>
        {nextTier && (
          <div style={{ fontSize: 12, color: 'var(--silver)', marginTop: 2 }}>
            {Math.max(0, nextTier.minRating - profile.rating)} Elo to {nextTier.displayName}
          </div>
        )}
      </RoyalCard>

      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(4, 1fr)', gap: 8 }}>
        <StatCard label="Wins" value={String(profile.wins)} color="var(--emerald)" />
        <StatCard label="Losses" value={String(profile.losses)} color="var(--crimson)" />
        <StatCard label="Draws" value={String(profile.draws)} color="var(--cyan)" />
        <StatCard label="Win %" value={`${winRate}%`} color="var(--champagne)" />
      </div>

      <RoyalCard style={{ padding: 16, display: 'flex', flexDirection: 'column', gap: 8 }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
          <span style={{ fontWeight: 700, fontSize: 15, color: 'var(--ivory)' }}>Season 1 Progression</span>
          <span style={{ fontWeight: 700, fontSize: 14, color: 'var(--cyan)' }}>{profile.seasonPoints} SP</span>
        </div>
        <div style={{ height: 10, borderRadius: 6, background: 'var(--sapphire-elevated)', overflow: 'hidden' }}>
          <div style={{ width: `${seasonPct}%`, height: '100%', background: 'var(--gold)', transition: 'width 240ms ease' }} />
        </div>
        <div style={{ fontSize: 11, color: 'var(--silver)' }}>
          {200 - (profile.seasonPoints % 200)} SP to next royal milestone
        </div>
      </RoyalCard>

      <div style={{ display: 'flex', gap: 10 }}>
        <GoldButton style={{ flex: 1 }} onClick={onOpenHistory}>Match History</GoldButton>
        <button type="button" className="outline-btn" style={{ flex: 1, height: 52 }} onClick={onOpenSettings}>
          Settings
        </button>
      </div>

      {cloudReady ? (
        isSignedInCloud ? (
          <button
            type="button"
            className="outline-btn"
            disabled={authBusy}
            style={{ width: '100%', borderColor: 'rgba(244,63,94,0.5)', color: 'var(--crimson)' }}
            onClick={onSignOut}
          >
            <LogOut size={16} /> {authBusy ? 'Signing Out…' : 'Sign Out'}
          </button>
        ) : (
          <RoyalCard style={{ padding: 16, display: 'flex', flexDirection: 'column', gap: 10 }}>
            <div style={{ fontWeight: 700, fontSize: 15, color: 'var(--champagne)' }}>
              Sign in with your Royalemate Android Account
            </div>
            <div style={{ fontSize: 13, color: 'var(--silver)', lineHeight: 1.5 }}>
              Continue with the same <strong>Google account</strong> you use on Android to load your Elo rating, rankings, match history, avatar, and settings.
            </div>
            <GoldButton disabled={authBusy} onClick={onSignIn}>
              {authBusy ? 'Connecting to Google…' : 'Continue with Google'}
            </GoldButton>
          </RoyalCard>
        )
      ) : (
        <RoyalCard style={{ padding: 16, display: 'flex', flexDirection: 'column', gap: 8 }}>
          <div style={{ fontWeight: 700, fontSize: 14, color: 'var(--champagne)' }}>
            Firebase Web Setup Needed for Account Sync
          </div>
          <div style={{ fontSize: 12, color: 'var(--silver)', lineHeight: 1.55 }}>
            Real Google Sign-In uses the same Firebase project as Android (<code style={{ color: 'var(--cyan)' }}>gen-lang-client-0591831685</code>). Add these environment variables in Vercel (or <code style={{ color: 'var(--cyan)' }}>.env</code>) and redeploy to sign in:
          </div>
          <div
            style={{
              fontFamily: 'ui-monospace, SFMono-Regular, Menlo, monospace',
              fontSize: 11,
              color: 'var(--cyan)',
              background: 'rgba(7,11,22,0.7)',
              border: '1px solid rgba(56,189,248,0.3)',
              borderRadius: 10,
              padding: '8px 10px',
              lineHeight: 1.6,
            }}
          >
            {missingEnvKeys.map((k) => (
              <div key={k}>{k}</div>
            ))}
          </div>
          <div style={{ fontSize: 11, color: 'var(--muted)' }}>
            Guest Mode stays strictly local until Firebase Web keys are configured.
          </div>
        </RoyalCard>
      )}

      {editing && (
        <div className="modal-backdrop" onClick={() => setEditing(false)}>
          <div className="modal-card" style={{ display: 'flex', flexDirection: 'column', gap: 12 }} onClick={(e) => e.stopPropagation()}>
            <h3 className="font-display" style={{ margin: 0, color: 'var(--champagne)', fontSize: 20 }}>
              Edit Display Name
            </h3>
            <input
              className="royal-input"
              maxLength={30}
              value={draftName}
              onChange={(e) => setDraftName(e.target.value)}
            />
            <div style={{ display: 'flex', gap: 10 }}>
              <button type="button" className="outline-btn" style={{ flex: 1 }} onClick={() => setEditing(false)}>Cancel</button>
              <GoldButton
                style={{ flex: 1 }}
                disabled={draftName.trim().length < 2}
                onClick={() => {
                  onUpdateName(draftName.trim());
                  setEditing(false);
                }}
              >
                Save
              </GoldButton>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

function StatCard({ label, value, color }: { label: string; value: string; color: string }) {
  return (
    <div
      style={{
        background: 'var(--sapphire)',
        border: `1px solid ${color}55`,
        borderRadius: 12,
        padding: '12px 4px',
        textAlign: 'center',
      }}
    >
      <div style={{ fontWeight: 800, fontSize: 18, color }}>{value}</div>
      <div style={{ fontSize: 11, color: 'var(--silver)' }}>{label}</div>
    </div>
  );
}

export function MatchHistoryScreen({
  entries,
  isSignedInCloud,
  onBack,
}: {
  entries: MatchHistoryEntry[];
  isSignedInCloud: boolean;
  onBack: () => void;
}) {
  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
      <div style={{ display: 'flex', alignItems: 'center', gap: 4 }}>
        <button type="button" className="icon-btn" onClick={onBack} aria-label="Back">
          <ArrowLeft size={21} />
        </button>
        <SectionHeader
          title="Match History"
          subtitle={
            isSignedInCloud
              ? 'Cloud match history shared with your Android account.'
              : 'Local Guest Mode history on this browser.'
          }
        />
      </div>

      {entries.length === 0 ? (
        <RoyalCard style={{ padding: 24, textAlign: 'center', display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 6 }}>
          <History size={36} color="#E2B95F" />
          <div style={{ fontWeight: 700, color: 'var(--ivory)' }}>No matches recorded yet.</div>
          <div style={{ fontSize: 13, color: 'var(--silver)' }}>Play against AI or challenge a rival online!</div>
        </RoyalCard>
      ) : (
        entries.map((entry) => {
          const resultColor =
            entry.result === 'WIN' ? 'var(--emerald)' : entry.result === 'LOSS' ? 'var(--crimson)' : 'var(--cyan)';
          const dateStr = new Date(entry.playedAtMs).toLocaleString(undefined, {
            month: 'short',
            day: 'numeric',
            hour: '2-digit',
            minute: '2-digit',
          });
          return (
            <div
              key={entry.id}
              style={{
                background: 'var(--sapphire)',
                border: `1px solid ${resultColor}58`,
                borderRadius: 14,
                padding: 14,
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'space-between',
                gap: 8,
              }}
            >
              <div>
                <div style={{ fontWeight: 700, fontSize: 15, color: 'var(--ivory)' }}>vs {entry.opponentName}</div>
                <div style={{ fontSize: 11, color: 'var(--silver)' }}>
                  {entry.mode.replace('_', ' ')} · {entry.endReason.replace('_', ' ')}
                </div>
                <div style={{ fontSize: 11, color: 'var(--muted)' }}>
                  Score {entry.playerScore}–{entry.opponentScore} · {entry.turns} turns · {dateStr}
                </div>
              </div>
              <div style={{ textAlign: 'right', flexShrink: 0 }}>
                <div style={{ fontWeight: 800, fontSize: 14, color: resultColor }}>{entry.result}</div>
                {entry.ratingDelta !== 0 && (
                  <div style={{ fontSize: 11, color: resultColor }}>
                    {entry.ratingDelta > 0 ? `+${entry.ratingDelta}` : entry.ratingDelta} Elo
                  </div>
                )}
              </div>
            </div>
          );
        })
      )}
    </div>
  );
}

export function SettingsScreen({
  profile,
  isSignedInCloud,
  onUpdate,
  onBack,
}: {
  profile: UserProfile;
  isSignedInCloud: boolean;
  onUpdate: (patch: Partial<UserProfile>) => void;
  onBack: () => void;
}) {
  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
      <div style={{ display: 'flex', alignItems: 'center', gap: 4 }}>
        <button type="button" className="icon-btn" onClick={onBack} aria-label="Back">
          <ArrowLeft size={21} />
        </button>
        <SectionHeader
          title="Settings"
          subtitle={
            isSignedInCloud
              ? 'Changes sync automatically with your Android app.'
              : 'Saved locally for Guest Mode.'
          }
        />
      </div>

      <RoyalCard style={{ padding: 16, display: 'flex', flexDirection: 'column', gap: 10 }}>
        <div style={{ fontWeight: 700, fontSize: 15, color: 'var(--champagne)' }}>Chessboard Theme</div>
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 8 }}>
          {(Object.keys(BOARD_PALETTES) as BoardThemeOption[]).map((id) => {
            const pal = BOARD_PALETTES[id];
            const selected = profile.boardTheme === id;
            return (
              <button
                key={id}
                type="button"
                onClick={() => onUpdate({ boardTheme: id })}
                style={{
                  borderRadius: 12,
                  padding: 10,
                  background: selected ? 'var(--sapphire-elevated)' : 'rgba(7,11,22,0.6)',
                  border: `${selected ? '2px' : '1px'} solid ${selected ? 'var(--gold)' : 'var(--indigo-border)'}`,
                  display: 'flex',
                  flexDirection: 'column',
                  alignItems: 'center',
                  gap: 6,
                  cursor: 'pointer',
                }}
              >
                <div style={{ display: 'flex', borderRadius: 4, overflow: 'hidden' }}>
                  <div style={{ width: 18, height: 18, background: pal.lightSquare }} />
                  <div style={{ width: 18, height: 18, background: pal.darkSquare }} />
                </div>
                <span style={{ fontSize: 12, fontWeight: 600, color: selected ? 'var(--champagne)' : 'var(--silver)' }}>
                  {pal.shortName}
                </span>
              </button>
            );
          })}
        </div>
      </RoyalCard>

      <RoyalCard style={{ padding: '8px 16px' }}>
        <SettingToggle label="Show Legal Move Hints" checked={profile.showHints} onChange={(v) => onUpdate({ showHints: v })} />
        <SettingToggle label="Show Board Coordinates (a-h, 1-8)" checked={profile.showCoordinates} onChange={(v) => onUpdate({ showCoordinates: v })} />
        <SettingToggle label="Auto-Flip Board in Local Duel" checked={profile.autoFlipLocal} onChange={(v) => onUpdate({ autoFlipLocal: v })} />
        <SettingToggle label="Sound Effects" checked={profile.soundEnabled} onChange={(v) => onUpdate({ soundEnabled: v })} />
        <SettingToggle label="Haptic Feedback (Vibration)" checked={profile.hapticsEnabled} onChange={(v) => onUpdate({ hapticsEnabled: v })} />
      </RoyalCard>

      <RoyalCard style={{ padding: 16, display: 'flex', flexDirection: 'column', gap: 8 }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
          <Shield size={19} color="#34D399" />
          <span style={{ fontWeight: 700, fontSize: 15, color: 'var(--champagne)' }}>
            Royalemate v2.0 Rules & Anti-Cheat
          </span>
        </div>
        <div style={{ fontSize: 13, color: 'var(--silver)', lineHeight: 1.6 }}>
          • Liquidity: Start 5 · Max 10 · +1 both players after every move<br />
          • Costs / Values: Pawn 1 · Bishop 3 · Rook 4 · Knight 5 · Queen 7<br />
          • Limits: Max 8 Pawns, 4 B/R/N/Q, 1 King (16 total active)<br />
          • Promotion: Strictly respects the max 4 active Queens cap<br />
          • Clock: Shared 15:00 timer · Endgame scores surviving pieces only<br />
          • Integrity: Monotonic turn sequence & rule-verified mutations
        </div>
      </RoyalCard>
    </div>
  );
}

function SettingToggle({
  label,
  checked,
  onChange,
}: {
  label: string;
  checked: boolean;
  onChange: (val: boolean) => void;
}) {
  return (
    <div
      style={{
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'space-between',
        gap: 12,
        padding: '10px 0',
        borderBottom: '1px solid rgba(43,65,115,0.35)',
      }}
    >
      <span style={{ fontSize: 14, color: 'var(--ivory)' }}>{label}</span>
      <button
        type="button"
        role="switch"
        aria-checked={checked}
        className={`toggle-track ${checked ? 'on' : ''}`}
        onClick={() => onChange(!checked)}
      >
        <span className="toggle-thumb" />
      </button>
    </div>
  );
}
