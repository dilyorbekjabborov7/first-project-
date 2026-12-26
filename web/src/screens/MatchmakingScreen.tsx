import React, { useEffect, useState } from 'react';
import { ArrowLeft, Copy, PlusCircle, Radar } from 'lucide-react';
import {
  cancelCloudRoom,
  createCloudRoom,
  isCloudConfigured,
  joinCloudRoomByCode,
  joinExistingCloudRoom,
  subscribeRoom,
  subscribeWaitingRooms,
} from '../data/firebaseClient';
import type { MatchRoom, UserProfile } from '../data/types';
import { GoldButton, RoyalCard } from '../components/RoyalComponents';

export function MatchmakingScreen({
  profile,
  initialMode,
  isSignedInCloud,
  missingEnvKeys,
  onSignInCloud,
  onRoomReady,
  onStartLocalDuel,
  onBack,
  onToast,
}: {
  profile: UserProfile;
  initialMode: 'QUICK' | 'PRIVATE' | 'RANKED';
  isSignedInCloud: boolean;
  missingEnvKeys: string[];
  onSignInCloud: () => void;
  onRoomReady: (room: MatchRoom) => void;
  onStartLocalDuel: () => void;
  onBack: () => void;
  onToast: (msg: string) => void;
}) {
  const cloudReady = isCloudConfigured();
  const [rooms, setRooms] = useState<MatchRoom[]>([]);
  const [hostedRoom, setHostedRoom] = useState<MatchRoom | null>(null);
  const [joinCode, setJoinCode] = useState('');
  const [busy, setBusy] = useState(false);

  const modeLabel = initialMode === 'RANKED' ? 'Ranked Arena' : initialMode === 'PRIVATE' ? 'Private Room' : 'Quick Match';

  useEffect(() => {
    if (!cloudReady || !isSignedInCloud) return;
    return subscribeWaitingRooms(
      (list) => setRooms(list.filter((r) => r.whiteUserId !== profile.userId)),
      (msg) => onToast(msg)
    );
  }, [cloudReady, isSignedInCloud, profile.userId]);

  useEffect(() => {
    if (!hostedRoom) return;
    return subscribeRoom(hostedRoom.id, (updated) => {
      if (updated && updated.status === 'ACTIVE') {
        onRoomReady(updated);
      }
    });
  }, [hostedRoom?.id]);

  const handleCreate = async () => {
    setBusy(true);
    try {
      const created = await createCloudRoom(initialMode, profile);
      setHostedRoom(created);
    } catch (e) {
      onToast(e instanceof Error ? e.message : 'Could not create room.');
    } finally {
      setBusy(false);
    }
  };

  const handleJoinCode = async () => {
    setBusy(true);
    try {
      const joined = await joinCloudRoomByCode(joinCode, profile);
      onRoomReady(joined);
    } catch (e) {
      onToast(e instanceof Error ? e.message : 'Room not found.');
    } finally {
      setBusy(false);
    }
  };

  const handleJoinExisting = async (room: MatchRoom) => {
    setBusy(true);
    try {
      const joined = await joinExistingCloudRoom(room, profile);
      onRoomReady(joined);
    } catch (e) {
      onToast(e instanceof Error ? e.message : 'Failed to join room.');
    } finally {
      setBusy(false);
    }
  };

  const handleCopyCode = async (code: string) => {
    try {
      await navigator.clipboard.writeText(code);
      onToast(`Room code ${code} copied!`);
    } catch {
      onToast(`Room code: ${code}`);
    }
  };

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
      <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
        <button
          type="button"
          className="icon-btn"
          onClick={() => {
            if (hostedRoom) cancelCloudRoom(hostedRoom.id).catch(() => {});
            onBack();
          }}
          aria-label="Back"
        >
          <ArrowLeft size={21} />
        </button>
        <div>
          <h2 className="font-display" style={{ margin: 0, fontSize: 22, color: 'var(--champagne)' }}>{modeLabel}</h2>
          <p style={{ margin: 0, fontSize: 12, color: 'var(--silver)' }}>
            Real-time multiplayer matchmaking & room sync
          </p>
        </div>
      </div>

      {!cloudReady ? (
        <RoyalCard style={{ padding: 20, textAlign: 'center', display: 'flex', flexDirection: 'column', gap: 12 }}>
          <div style={{ fontSize: 17, fontWeight: 700, color: 'var(--champagne)' }}>
            Online Server Config Required
          </div>
          <p style={{ margin: 0, fontSize: 13, color: 'var(--silver)', lineHeight: 1.5 }}>
            Add these Firebase Web environment variables when hosting this website to enable live online PvP rooms, Ranked matchmaking, and Google Sign-In with your Android account:
          </p>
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
              textAlign: 'left',
            }}
          >
            {missingEnvKeys.map((k) => (
              <div key={k}>{k}</div>
            ))}
          </div>
          <p style={{ margin: 0, fontSize: 12, color: 'var(--muted)' }}>
            Meanwhile, you can play <strong>Local Duel (Pass &amp; Play)</strong> or any of the <strong>4 Royal AI</strong> levels right now!
          </p>
          <GoldButton onClick={onStartLocalDuel}>Play Local Duel on This Phone</GoldButton>
        </RoyalCard>
      ) : !isSignedInCloud ? (
        <RoyalCard style={{ padding: 20, textAlign: 'center', display: 'flex', flexDirection: 'column', gap: 12 }}>
          <div style={{ fontSize: 17, fontWeight: 700, color: 'var(--champagne)' }}>
            Sign In for Online Play
          </div>
          <p style={{ margin: 0, fontSize: 13, color: 'var(--silver)' }}>
            Sign in with Google to host rooms, join live opponents, and sync your Ranked Elo rating.
          </p>
          <GoldButton onClick={onSignInCloud}>Sign in with Google</GoldButton>
        </RoyalCard>
      ) : (
        <>
          <RoyalCard style={{ padding: 20, textAlign: 'center', display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 12 }}>
            {hostedRoom ? (
              <>
                <div
                  style={{
                    width: 72,
                    height: 72,
                    borderRadius: '50%',
                    background: 'rgba(56,189,248,0.2)',
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                    animation: 'pulse-radar 1.6s ease-in-out infinite',
                  }}
                >
                  <Radar size={34} color="#38BDF8" />
                </div>
                <div style={{ fontSize: 18, fontWeight: 700, color: 'var(--ivory)' }}>Waiting for Opponent…</div>
                <div style={{ fontSize: 13, color: 'var(--silver)' }}>Share this room code with a friend:</div>
                <button
                  type="button"
                  onClick={() => handleCopyCode(hostedRoom.roomCode)}
                  style={{
                    display: 'inline-flex',
                    alignItems: 'center',
                    gap: 10,
                    padding: '10px 20px',
                    borderRadius: 12,
                    background: 'var(--sapphire-elevated)',
                    border: '1.5px solid var(--gold)',
                    color: 'var(--champagne)',
                    cursor: 'pointer',
                  }}
                >
                  <span className="font-display" style={{ fontSize: 28, letterSpacing: 4 }}>
                    {hostedRoom.roomCode}
                  </span>
                  <Copy size={18} />
                </button>
                <div style={{ display: 'flex', gap: 10, width: '100%' }}>
                  <button
                    type="button"
                    className="outline-btn"
                    style={{ flex: 1 }}
                    onClick={() => {
                      cancelCloudRoom(hostedRoom.id).catch(() => {});
                      setHostedRoom(null);
                    }}
                  >
                    Cancel Room
                  </button>
                  <GoldButton style={{ flex: 1 }} onClick={() => onRoomReady(hostedRoom)}>
                    Open Board
                  </GoldButton>
                </div>
              </>
            ) : (
              <>
                <PlusCircle size={38} color="#E2B95F" />
                <div style={{ fontSize: 18, fontWeight: 700, color: 'var(--ivory)' }}>
                  Host a New {modeLabel} Table
                </div>
                <div style={{ fontSize: 13, color: 'var(--silver)' }}>
                  Creates an authoritative room with 5 starting Liquidity and a 15:00 shared timer.
                </div>
                <GoldButton disabled={busy} onClick={handleCreate}>
                  CREATE {modeLabel.toUpperCase()} ROOM
                </GoldButton>
              </>
            )}
          </RoyalCard>

          <RoyalCard style={{ padding: 16, display: 'flex', flexDirection: 'column', gap: 10 }}>
            <div style={{ fontWeight: 700, color: 'var(--champagne)', fontSize: 15 }}>Join Private Room by Code</div>
            <div style={{ display: 'flex', gap: 10 }}>
              <input
                className="royal-input"
                placeholder="RM7K2P"
                maxLength={6}
                value={joinCode}
                onChange={(e) => setJoinCode(e.target.value.toUpperCase())}
                style={{ flex: 1, letterSpacing: 2, fontWeight: 700 }}
              />
              <GoldButton
                disabled={busy || joinCode.length !== 6}
                onClick={handleJoinCode}
                style={{ width: 96 }}
              >
                JOIN
              </GoldButton>
            </div>
          </RoyalCard>

          <div style={{ fontSize: 11, fontWeight: 700, letterSpacing: 1.3, color: 'var(--gold)' }}>
            OPEN MATCHMAKING TABLES
          </div>
          {rooms.length === 0 ? (
            <RoyalCard style={{ padding: 20, textAlign: 'center' }}>
              <div style={{ fontWeight: 700, color: 'var(--ivory)', marginBottom: 4 }}>
                No open opponents waiting yet.
              </div>
              <div style={{ fontSize: 13, color: 'var(--silver)' }}>
                Host a room above or challenge the Royal AI while waiting!
              </div>
            </RoyalCard>
          ) : (
            rooms.map((r) => (
              <button
                key={r.id}
                type="button"
                onClick={() => handleJoinExisting(r)}
                style={{
                  width: '100%',
                  background: 'var(--sapphire-elevated)',
                  border: '1px solid rgba(52,211,153,0.4)',
                  borderRadius: 14,
                  padding: 14,
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'space-between',
                  textAlign: 'left',
                  cursor: 'pointer',
                }}
              >
                <div>
                  <div style={{ fontWeight: 700, color: 'var(--ivory)' }}>
                    {r.whiteDisplayName} ({r.whiteRating})
                  </div>
                  <div style={{ fontSize: 12, color: 'var(--silver)' }}>
                    {r.mode} · Code {r.roomCode}
                  </div>
                </div>
                <span
                  style={{
                    padding: '6px 12px',
                    borderRadius: 8,
                    background: 'rgba(52,211,153,0.2)',
                    color: 'var(--emerald)',
                    fontWeight: 700,
                    fontSize: 12,
                  }}
                >
                  JOIN
                </span>
              </button>
            ))
          )}
        </>
      )}
    </div>
  );
}
