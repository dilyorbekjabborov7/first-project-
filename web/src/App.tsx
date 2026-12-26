import React, { useCallback, useEffect, useState } from 'react';
import {
  type EndReason,
  GAME_MODE_META,
  type GameMode,
  rankTierForRating,
} from './game/models';
import { calculateEloDelta } from './game/elo';
import {
  isCloudConfigured,
  recordCloudMatchHistory,
  signInWithGoogleWeb,
  signOutWeb,
  subscribeAuth,
  subscribeCloudHistory,
  upsertCloudProfile,
} from './data/firebaseClient';
import {
  loadLocalBrackets,
  loadLocalHistory,
  loadLocalProfile,
  loadLocalTournaments,
  saveLocalBrackets,
  saveLocalHistory,
  saveLocalProfile,
  saveLocalTournaments,
} from './data/storage';
import type {
  BracketMatchDoc,
  MatchHistoryEntry,
  MatchRoom,
  TournamentDoc,
  UserProfile,
} from './data/types';
import { type AppRoute, BottomNav } from './components/RoyalComponents';
import { SplashScreen } from './screens/SplashScreen';
import { MainMenuScreen } from './screens/MainMenuScreen';
import { GameModeScreen } from './screens/GameModeScreen';
import { MatchmakingScreen } from './screens/MatchmakingScreen';
import { GameplayScreen } from './screens/GameplayScreen';
import { LeaderboardScreen, TournamentScreen } from './screens/CompetitiveScreens';
import { MatchHistoryScreen, ProfileScreen, SettingsScreen } from './screens/ProfileHistorySettingsScreens';

export function App() {
  const cloudReady = isCloudConfigured();
  const [showSplash, setShowSplash] = useState(true);
  const [route, setRoute] = useState<AppRoute>('HOME');
  const [isSignedInCloud, setIsSignedInCloud] = useState(false);

  const [profile, setProfile] = useState<UserProfile>(() => loadLocalProfile());
  const [history, setHistory] = useState<MatchHistoryEntry[]>(() => loadLocalHistory());
  const [localTournaments, setLocalTournaments] = useState<TournamentDoc[]>(() => loadLocalTournaments());
  const [localBrackets, setLocalBrackets] = useState<Record<string, BracketMatchDoc[]>>(() => loadLocalBrackets());

  const [activeMode, setActiveMode] = useState<GameMode>('AI_INTERMEDIATE');
  const [activeRoom, setActiveRoom] = useState<MatchRoom | null>(null);
  const [matchKey, setMatchKey] = useState(0);
  const [matchmakingMode, setMatchmakingMode] = useState<'QUICK' | 'PRIVATE' | 'RANKED'>('QUICK');
  const [toast, setToast] = useState<string | null>(null);

  const showToast = useCallback((msg: string) => {
    setToast(msg);
    window.setTimeout(() => {
      setToast((cur) => (cur === msg ? null : cur));
    }, 2800);
  }, []);

  // Optional Firebase Auth sync
  useEffect(() => {
    if (!cloudReady) return;
    return subscribeAuth((user) => {
      setIsSignedInCloud(!!user);
      if (user) {
        setProfile((prev) => {
          const merged: UserProfile = {
            ...prev,
            id: user.uid,
            userId: user.uid,
            displayName: user.displayName || prev.displayName,
            email: user.email ?? prev.email,
            photoUrl: user.photoURL ?? prev.photoUrl,
          };
          saveLocalProfile(merged);
          upsertCloudProfile(merged).catch(() => {});
          return merged;
        });
      }
    });
  }, [cloudReady]);

  useEffect(() => {
    if (!cloudReady || !isSignedInCloud) return;
    return subscribeCloudHistory(profile.userId, (entries) => {
      if (entries.length > 0) setHistory(entries);
    });
  }, [cloudReady, isSignedInCloud, profile.userId]);

  const updateProfile = useCallback(
    (patch: Partial<UserProfile>) => {
      setProfile((prev) => {
        const nextRating = patch.rating ?? prev.rating;
        const next: UserProfile = {
          ...prev,
          ...patch,
          rating: nextRating,
          tier: rankTierForRating(nextRating).id,
        };
        saveLocalProfile(next);
        if (cloudReady && isSignedInCloud) upsertCloudProfile(next).catch(() => {});
        return next;
      });
    },
    [cloudReady, isSignedInCloud]
  );

  const handleSignIn = async () => {
    try {
      await signInWithGoogleWeb();
      showToast('Signed in with Google!');
    } catch (e) {
      showToast(e instanceof Error ? e.message : 'Sign-in failed.');
    }
  };

  const handleSignOut = async () => {
    await signOutWeb();
    showToast('Signed out.');
  };

  const startOfflineMatch = (mode: GameMode) => {
    setActiveMode(mode);
    setActiveRoom(null);
    setMatchKey((k) => k + 1);
    setRoute('GAMEPLAY');
  };

  const startOnlineMatch = (room: MatchRoom) => {
    const mode: GameMode =
      room.mode === 'RANKED'
        ? 'RANKED'
        : room.mode === 'PRIVATE'
          ? 'PVP_PRIVATE'
          : room.mode === 'TOURNAMENT'
            ? 'TOURNAMENT'
            : 'PVP_QUICK';
    setActiveMode(mode);
    setActiveRoom(room);
    setMatchKey((k) => k + 1);
    setRoute('GAMEPLAY');
  };

  const handleRecordResult = useCallback(
    (payload: {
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
    }): number | null => {
      const score = payload.result === 'WIN' ? 1 : payload.result === 'DRAW' ? 0.5 : 0;
      const isRanked = GAME_MODE_META[payload.mode].isRanked;
      const delta = isRanked ? calculateEloDelta(profile.rating, payload.opponentRating, score) : 0;
      const spGain = payload.result === 'WIN' ? 40 : payload.result === 'DRAW' ? 15 : 8;

      updateProfile({
        rating: Math.max(400, profile.rating + delta),
        wins: profile.wins + (payload.result === 'WIN' ? 1 : 0),
        losses: profile.losses + (payload.result === 'LOSS' ? 1 : 0),
        draws: profile.draws + (payload.result === 'DRAW' ? 1 : 0),
        seasonPoints: profile.seasonPoints + spGain,
      });

      const entry: MatchHistoryEntry = {
        id: `m_${Date.now()}`,
        userId: profile.userId,
        opponentName: payload.opponentName,
        opponentId: payload.opponentId,
        mode: payload.mode,
        result: payload.result,
        endReason: payload.endReason,
        playerScore: payload.playerScore,
        opponentScore: payload.opponentScore,
        turns: payload.turns,
        durationSeconds: payload.durationSeconds,
        ratingDelta: delta,
        playedAtMs: Date.now(),
      };
      setHistory((prev) => {
        const next = [entry, ...prev].slice(0, 60);
        saveLocalHistory(next);
        return next;
      });
      if (cloudReady && isSignedInCloud) {
        recordCloudMatchHistory({
          userId: profile.userId,
          opponentName: payload.opponentName,
          opponentId: payload.opponentId,
          mode: payload.mode,
          result: payload.result,
          endReason: payload.endReason,
          playerScore: payload.playerScore,
          opponentScore: payload.opponentScore,
          turns: payload.turns,
          durationSeconds: payload.durationSeconds,
          ratingDelta: delta,
        }).catch(() => {});
      }
      return isRanked ? delta : null;
    },
    [profile, updateProfile, cloudReady, isSignedInCloud]
  );

  // Local tournament helpers
  const createLocalTournament = (name: string, maxPlayers: number, minRating: number) => {
    const t: TournamentDoc = {
      id: `cup_${Date.now()}`,
      name,
      creatorUid: profile.userId,
      status: 'REGISTRATION',
      maxPlayers,
      participantUids: [profile.userId],
      participantNames: [profile.displayName],
      entryMinRating: minRating,
    };
    const next = [t, ...localTournaments];
    setLocalTournaments(next);
    saveLocalTournaments(next);
    showToast(`Created ${name}!`);
  };

  const joinLocalTournament = (t: TournamentDoc) => {
    if (t.participantUids.includes(profile.userId)) return;
    const next = localTournaments.map((item) =>
      item.id === t.id
        ? {
            ...item,
            participantUids: [...item.participantUids, profile.userId],
            participantNames: [...item.participantNames, profile.displayName],
          }
        : item
    );
    setLocalTournaments(next);
    saveLocalTournaments(next);
  };

  const startLocalTournament = (t: TournamentDoc) => {
    const names = [...t.participantNames];
    const uids = [...t.participantUids];
    while (names.length < t.maxPlayers) {
      const idx = names.length + 1;
      names.push(`Royal Bot #${idx}`);
      uids.push(`bot_${idx}`);
    }
    const matches: BracketMatchDoc[] = [];
    for (let i = 0; i < names.length; i += 2) {
      matches.push({
        id: `${t.id}_r1_${i / 2}`,
        tournamentId: t.id,
        round: 1,
        slot: i / 2,
        playerAUid: uids[i],
        playerAName: names[i],
        playerBUid: uids[i + 1],
        playerBName: names[i + 1],
        winnerUid: '',
        winnerName: '',
        status: 'READY',
        roomId: '',
      });
    }
    const nextB = { ...localBrackets, [t.id]: matches };
    setLocalBrackets(nextB);
    saveLocalBrackets(nextB);
    const nextT = localTournaments.map((item) =>
      item.id === t.id ? { ...item, status: 'IN_PROGRESS' as const, participantNames: names, participantUids: uids } : item
    );
    setLocalTournaments(nextT);
    saveLocalTournaments(nextT);
    showToast('Tournament bracket generated!');
  };

  if (showSplash) {
    return (
      <div className="app-shell">
        <SplashScreen onFinished={() => setShowSplash(false)} />
      </div>
    );
  }

  const showBottomNav =
    route === 'HOME' ||
    route === 'MODES' ||
    route === 'RANKS' ||
    route === 'TOURNAMENTS' ||
    route === 'PROFILE';

  return (
    <div className="app-shell">
      {route === 'GAMEPLAY' ? (
        <GameplayScreen
          key={matchKey}
          mode={activeMode}
          onlineRoomInitial={activeRoom}
          profile={profile}
          onRecordResult={handleRecordResult}
          onExitToMenu={() => setRoute('HOME')}
          onPlayAgain={(m) => {
            if (!GAME_MODE_META[m].isOnline) startOfflineMatch(m);
            else setRoute('MATCHMAKING');
          }}
        />
      ) : (
        <main className="app-main">
          {route === 'HOME' && (
            <MainMenuScreen
              profile={profile}
              onQuickPlayAi={() => startOfflineMatch('AI_INTERMEDIATE')}
              onOpenModes={() => setRoute('MODES')}
              onOpenOnlineQuick={() => {
                setMatchmakingMode('QUICK');
                setRoute('MATCHMAKING');
              }}
              onOpenPrivateRoom={() => {
                setMatchmakingMode('PRIVATE');
                setRoute('MATCHMAKING');
              }}
              onOpenRanked={() => {
                setMatchmakingMode('RANKED');
                setRoute('MATCHMAKING');
              }}
              onOpenLeaderboard={() => setRoute('RANKS')}
              onOpenTournaments={() => setRoute('TOURNAMENTS')}
              onOpenHistory={() => setRoute('HISTORY')}
              onOpenSettings={() => setRoute('SETTINGS')}
            />
          )}

          {route === 'MODES' && (
            <GameModeScreen
              onStartOfflineMatch={startOfflineMatch}
              onStartOnlineMatchmaking={(m) => {
                setMatchmakingMode(m);
                setRoute('MATCHMAKING');
              }}
            />
          )}

          {route === 'MATCHMAKING' && (
            <MatchmakingScreen
              profile={profile}
              initialMode={matchmakingMode}
              isSignedInCloud={isSignedInCloud}
              onSignInCloud={handleSignIn}
              onRoomReady={startOnlineMatch}
              onStartLocalDuel={() => startOfflineMatch('LOCAL')}
              onBack={() => setRoute('MODES')}
              onToast={showToast}
            />
          )}

          {route === 'RANKS' && <LeaderboardScreen profile={profile} onToast={showToast} />}

          {route === 'TOURNAMENTS' && (
            <TournamentScreen
              profile={profile}
              localTournaments={localTournaments}
              localBrackets={localBrackets}
              onCreateLocal={createLocalTournament}
              onJoinLocal={joinLocalTournament}
              onStartLocal={startLocalTournament}
            />
          )}

          {route === 'PROFILE' && (
            <ProfileScreen
              profile={profile}
              cloudReady={cloudReady}
              isSignedInCloud={isSignedInCloud}
              onUpdateName={(n) => updateProfile({ displayName: n })}
              onOpenHistory={() => setRoute('HISTORY')}
              onOpenSettings={() => setRoute('SETTINGS')}
              onSignIn={handleSignIn}
              onSignOut={handleSignOut}
            />
          )}

          {route === 'HISTORY' && (
            <MatchHistoryScreen entries={history} onBack={() => setRoute('PROFILE')} />
          )}

          {route === 'SETTINGS' && (
            <SettingsScreen
              profile={profile}
              onUpdate={updateProfile}
              onBack={() => setRoute('PROFILE')}
            />
          )}
        </main>
      )}

      {showBottomNav && <BottomNav currentRoute={route} onNavigate={setRoute} />}
      {toast && <div className="snackbar">{toast}</div>}
    </div>
  );
}
