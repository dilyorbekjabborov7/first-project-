import React, { useEffect, useState } from 'react';
import { BarChart3, Plus, Trophy } from 'lucide-react';
import { getPieceImageUrl, rankTierForRating } from '../game/models';
import { isCloudConfigured, subscribeBrackets, subscribeLeaderboard, subscribeTournaments } from '../data/firebaseClient';
import type { BracketMatchDoc, LeaderboardEntry, TournamentDoc, UserProfile } from '../data/types';
import { AccountAvatar, GoldButton, RoyalCard, SectionHeader } from '../components/RoyalComponents';

export function LeaderboardScreen({
  profile,
  onToast,
}: {
  profile: UserProfile;
  onToast: (msg: string) => void;
}) {
  const cloudReady = isCloudConfigured();
  const [selectedTier, setSelectedTier] = useState<string | null>(null);
  const [cloudEntries, setCloudEntries] = useState<LeaderboardEntry[]>([]);

  useEffect(() => {
    if (!cloudReady) return;
    return subscribeLeaderboard(setCloudEntries, onToast);
  }, [cloudReady]);

  const myTier = rankTierForRating(profile.rating);
  const entries: LeaderboardEntry[] = cloudReady
    ? cloudEntries
    : [
        {
          id: profile.userId,
          userId: profile.userId,
          displayName: profile.displayName,
          rating: profile.rating,
          tier: myTier.id,
          wins: profile.wins,
          losses: profile.losses,
          draws: profile.draws,
          seasonPoints: profile.seasonPoints,
        },
      ];

  const filtered = selectedTier ? entries.filter((e) => e.tier === selectedTier) : entries;

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
      <SectionHeader
        title="Rankings & Leaderboards"
        subtitle={cloudReady ? 'Season 1 · Real-time Elo standings across Royalemate.' : 'Local standing (connect Firebase for global rankings).'}
      />

      <RoyalCard borderColor="rgba(226,185,95,0.7)" style={{ padding: 14, display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
          <AccountAvatar
            photoUrl={profile.photoUrl}
            tierId={myTier.id}
            displayName={profile.displayName}
            size={44}
            borderColor="rgba(226,185,95,0.75)"
          />
          <div>
            <div style={{ fontWeight: 700, fontSize: 15, color: 'var(--champagne)' }}>
              Your Standing · {profile.displayName}
            </div>
            <div style={{ fontSize: 12, color: 'var(--silver)' }}>
              {myTier.displayName} · {profile.wins}W {profile.losses}L {profile.draws}D
            </div>
          </div>
        </div>
        <div style={{ textAlign: 'right' }}>
          <div className="font-display" style={{ fontSize: 20, color: 'var(--ivory)' }}>{profile.rating}</div>
          <div style={{ fontSize: 11, color: 'var(--cyan)' }}>{profile.seasonPoints} SP</div>
        </div>
      </RoyalCard>

      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(4, 1fr)', gap: 6 }}>
        {[
          [null, 'All'],
          ['KNIGHT', 'Knight'],
          ['BISHOP', 'Bishop'],
          ['QUEEN', 'Queen'],
        ].map(([key, label]) => {
          const active = selectedTier === key;
          return (
            <button
              key={label}
              type="button"
              onClick={() => setSelectedTier(key)}
              style={{
                height: 44,
                borderRadius: 10,
                background: active ? 'rgba(226,185,95,0.2)' : 'var(--sapphire)',
                border: `1px solid ${active ? 'var(--gold)' : 'var(--indigo-border)'}`,
                color: active ? 'var(--champagne)' : 'var(--silver)',
                fontWeight: 600,
                fontSize: 13,
                cursor: 'pointer',
              }}
            >
              {label}
            </button>
          );
        })}
      </div>

      {filtered.length === 0 ? (
        <RoyalCard style={{ padding: 24, textAlign: 'center' }}>
          <BarChart3 size={34} color="#E2B95F" />
          <div style={{ fontWeight: 700, color: 'var(--ivory)', marginTop: 8 }}>No ranked players in this tier yet.</div>
          <div style={{ fontSize: 13, color: 'var(--silver)' }}>Play Ranked Arena matches to climb the ladder!</div>
        </RoyalCard>
      ) : (
        filtered.map((entry, idx) => {
          const rank = idx + 1;
          const isMe = entry.userId === profile.userId;
          const medalColor = rank === 1 ? '#FFD700' : rank === 2 ? '#C0C0C0' : rank === 3 ? '#CD7F32' : 'var(--muted)';
          return (
            <div
              key={entry.id}
              style={{
                background: isMe ? 'var(--sapphire-elevated)' : 'var(--sapphire)',
                border: `1px solid ${isMe ? 'var(--gold)' : 'rgba(43,65,115,0.65)'}`,
                borderRadius: 14,
                padding: '12px 14px',
                display: 'flex',
                alignItems: 'center',
                gap: 10,
              }}
            >
              <span style={{ fontWeight: 800, fontSize: 15, color: medalColor, width: 30, flexShrink: 0 }}>#{rank}</span>
              <AccountAvatar
                photoUrl={entry.photoUrl}
                tierId={entry.tier}
                displayName={entry.displayName}
                size={32}
                borderColor={isMe ? 'var(--gold)' : 'rgba(226,185,95,0.35)'}
              />
              <div style={{ flex: 1, minWidth: 0 }}>
                <div style={{ fontWeight: 700, fontSize: 14, color: 'var(--ivory)', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                  {isMe ? `${entry.displayName} (You)` : entry.displayName}
                </div>
                <div style={{ fontSize: 11, color: 'var(--silver)' }}>
                  {entry.tier.replace('_', ' ')} · {entry.wins}W {entry.losses}L {entry.draws}D
                </div>
              </div>
              <div style={{ textAlign: 'right' }}>
                <div style={{ fontWeight: 800, fontSize: 16, color: 'var(--champagne)' }}>{entry.rating}</div>
                <div style={{ fontSize: 11, color: 'var(--cyan)' }}>{entry.seasonPoints} SP</div>
              </div>
            </div>
          );
        })
      )}
    </div>
  );
}

export function TournamentScreen({
  profile,
  localTournaments,
  localBrackets,
  onCreateLocal,
  onJoinLocal,
  onStartLocal,
}: {
  profile: UserProfile;
  localTournaments: TournamentDoc[];
  localBrackets: Record<string, BracketMatchDoc[]>;
  onCreateLocal: (name: string, maxPlayers: number, minRating: number) => void;
  onJoinLocal: (t: TournamentDoc) => void;
  onStartLocal: (t: TournamentDoc) => void;
}) {
  const cloudReady = isCloudConfigured();
  const [cloudItems, setCloudItems] = useState<TournamentDoc[]>([]);
  const [showCreate, setShowCreate] = useState(false);
  const [viewing, setViewing] = useState<TournamentDoc | null>(null);
  const [cloudBrackets, setCloudBrackets] = useState<BracketMatchDoc[]>([]);
  const [name, setName] = useState('');
  const [maxPlayers, setMaxPlayers] = useState<4 | 8>(4);
  const [minRating, setMinRating] = useState('0');

  useEffect(() => {
    if (!cloudReady) return;
    return subscribeTournaments(setCloudItems);
  }, [cloudReady]);

  useEffect(() => {
    if (!cloudReady || !viewing) return;
    return subscribeBrackets(viewing.id, setCloudBrackets);
  }, [cloudReady, viewing?.id]);

  const items = cloudReady ? cloudItems : localTournaments;
  const activeBrackets = viewing ? (cloudReady ? cloudBrackets : localBrackets[viewing.id] ?? []) : [];

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 10 }}>
        <SectionHeader title="Tournaments" subtitle="Create cups, register, and follow live brackets." />
        <button
          type="button"
          onClick={() => setShowCreate(true)}
          style={{
            height: 44,
            padding: '0 14px',
            borderRadius: 12,
            border: 'none',
            background: 'var(--gold)',
            color: 'var(--obsidian)',
            fontWeight: 700,
            fontSize: 13,
            display: 'inline-flex',
            alignItems: 'center',
            gap: 4,
            cursor: 'pointer',
            flexShrink: 0,
          }}
        >
          <Plus size={16} /> Host
        </button>
      </div>

      {items.length === 0 ? (
        <RoyalCard style={{ padding: 24, textAlign: 'center', display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 6 }}>
          <Trophy size={38} color="#E2B95F" />
          <div style={{ fontWeight: 700, color: 'var(--ivory)' }}>No Active Tournaments</div>
          <div style={{ fontSize: 13, color: 'var(--silver)' }}>
            Host a 4- or 8-player Royalemate Cup to kick off competition.
          </div>
        </RoyalCard>
      ) : (
        items.map((t) => {
          const joined = t.participantUids.includes(profile.userId);
          const creator = t.creatorUid === profile.userId;
          return (
            <RoyalCard
              key={t.id}
              borderColor={t.status === 'IN_PROGRESS' ? 'rgba(56,189,248,0.55)' : 'rgba(226,185,95,0.35)'}
              style={{ padding: 16, display: 'flex', flexDirection: 'column', gap: 8 }}
            >
              <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 8 }}>
                <div style={{ fontWeight: 700, fontSize: 17, color: 'var(--champagne)' }}>{t.name}</div>
                <span
                  style={{
                    fontSize: 10,
                    fontWeight: 700,
                    padding: '4px 8px',
                    borderRadius: 8,
                    background:
                      t.status === 'IN_PROGRESS'
                        ? 'rgba(56,189,248,0.18)'
                        : t.status === 'COMPLETED'
                          ? 'rgba(52,211,153,0.18)'
                          : 'rgba(226,185,95,0.18)',
                    color:
                      t.status === 'IN_PROGRESS'
                        ? 'var(--cyan)'
                        : t.status === 'COMPLETED'
                          ? 'var(--emerald)'
                          : 'var(--champagne)',
                  }}
                >
                  {t.status.replace('_', ' ')}
                </span>
              </div>
              <div style={{ fontSize: 13, color: 'var(--silver)' }}>
                Players: {t.participantUids.length}/{t.maxPlayers} · Min Elo: {t.entryMinRating}
              </div>
              {t.winnerName && (
                <div style={{ fontSize: 13, fontWeight: 700, color: 'var(--emerald)', display: 'flex', alignItems: 'center', gap: 6 }}>
                  <img
                    className="piece-sprite-ui"
                    src={getPieceImageUrl('QUEEN', 'WHITE')}
                    alt=""
                    aria-hidden="true"
                    draggable={false}
                    style={{ width: 18, height: 18 }}
                  />
                  <span>Champion: {t.winnerName}</span>
                </div>
              )}
              <div style={{ display: 'flex', gap: 8 }}>
                {t.status === 'REGISTRATION' && !joined && !cloudReady && (
                  <GoldButton onClick={() => onJoinLocal(t)}>Register</GoldButton>
                )}
                {t.status === 'REGISTRATION' && creator && !cloudReady && (
                  <GoldButton onClick={() => onStartLocal(t)}>Start Bracket</GoldButton>
                )}
                {t.status !== 'REGISTRATION' && (
                  <button
                    type="button"
                    className="outline-btn"
                    style={{ width: '100%', borderColor: 'rgba(56,189,248,0.5)', color: 'var(--cyan)' }}
                    onClick={() => setViewing(t)}
                  >
                    View Bracket
                  </button>
                )}
              </div>
            </RoyalCard>
          );
        })
      )}

      {showCreate && (
        <div className="modal-backdrop" onClick={() => setShowCreate(false)}>
          <div className="modal-card" style={{ display: 'flex', flexDirection: 'column', gap: 12 }} onClick={(e) => e.stopPropagation()}>
            <h3 className="font-display" style={{ margin: 0, color: 'var(--champagne)', fontSize: 22 }}>Host Tournament</h3>
            <input
              className="royal-input"
              placeholder="Tournament Name"
              maxLength={40}
              value={name}
              onChange={(e) => setName(e.target.value)}
            />
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 8 }}>
              {([4, 8] as const).map((cnt) => (
                <button
                  key={cnt}
                  type="button"
                  onClick={() => setMaxPlayers(cnt)}
                  style={{
                    height: 44,
                    borderRadius: 10,
                    background: maxPlayers === cnt ? 'rgba(226,185,95,0.22)' : 'var(--sapphire-elevated)',
                    border: `1px solid ${maxPlayers === cnt ? 'var(--gold)' : 'var(--indigo-border)'}`,
                    color: maxPlayers === cnt ? 'var(--champagne)' : 'var(--silver)',
                    fontWeight: 700,
                    cursor: 'pointer',
                  }}
                >
                  {cnt} Players
                </button>
              ))}
            </div>
            <input
              className="royal-input"
              placeholder="Min Elo Rating"
              value={minRating}
              onChange={(e) => setMinRating(e.target.value.replace(/\D/g, '').slice(0, 4))}
            />
            <div style={{ display: 'flex', gap: 10 }}>
              <button type="button" className="outline-btn" style={{ flex: 1 }} onClick={() => setShowCreate(false)}>Cancel</button>
              <GoldButton
                style={{ flex: 1 }}
                disabled={name.trim().length < 3}
                onClick={() => {
                  onCreateLocal(name.trim(), maxPlayers, Number(minRating) || 0);
                  setName('');
                  setShowCreate(false);
                }}
              >
                Create
              </GoldButton>
            </div>
          </div>
        </div>
      )}

      {viewing && (
        <div className="modal-backdrop" onClick={() => setViewing(null)}>
          <div className="modal-card" style={{ display: 'flex', flexDirection: 'column', gap: 10 }} onClick={(e) => e.stopPropagation()}>
            <h3 className="font-display" style={{ margin: 0, color: 'var(--champagne)', fontSize: 20 }}>
              {viewing.name} · Bracket
            </h3>
            {activeBrackets.length === 0 ? (
              <p style={{ color: 'var(--silver)', fontSize: 13 }}>Generating bracket pairings…</p>
            ) : (
              activeBrackets.map((m) => (
                <div
                  key={m.id}
                  style={{
                    background: 'var(--sapphire-elevated)',
                    border: '1px solid var(--indigo-border)',
                    borderRadius: 12,
                    padding: 12,
                  }}
                >
                  <div style={{ fontSize: 11, color: 'var(--gold)', fontWeight: 700 }}>
                    Round {m.round} · Match {m.slot + 1} ({m.status})
                  </div>
                  <div style={{ fontSize: 15, fontWeight: 700, color: 'var(--ivory)', marginTop: 2 }}>
                    {m.playerAName || 'TBD'} vs {m.playerBName || 'TBD'}
                  </div>
                  {m.winnerName && (
                    <div style={{ fontSize: 12, color: 'var(--emerald)', marginTop: 2 }}>Winner: {m.winnerName}</div>
                  )}
                </div>
              ))
            )}
            <GoldButton onClick={() => setViewing(null)}>Close</GoldButton>
          </div>
        </div>
      )}
    </div>
  );
}
