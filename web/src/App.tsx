import React, { useCallback, useEffect, useState } from 'react';
import type { User } from 'firebase/auth';
import {
  type EndReason,
  GAME_MODE_META,
  type GameMode,
  preloadChessPieceAssets,
  rankTierForRating,
} from './game/models';
import { calculateEloDelta } from './game/elo';
import { computeSeasonPointsGain, sanitizeDisplayName } from './data/accountMapping';
import {
  completeGoogleRedirectSignIn,
  ensureCloudUserProfile,
  getMissingFirebaseEnvKeys,
  isCloudConfigured,
  recordCloudMatchResult,
  signInWithGoogleWeb,
  signOutWeb,
  subscribeAuth,
  subscribeCloudHistory,
  subscribeCloudProfile,
  updateCloudDisplayName,
  updateCloudSettings,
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
  const missingEnvKeys = cloudReady ? [] : getMissingFirebaseEnvKeys();
  const [showSplash, setShowSplash] = useState(true);
  const [route, setRoute] = useState<AppRoute>('HOME');

  // Firebase Auth & Firestore account state (kept strictly separate from Guest Mode)
  const [cloudUser, setCloudUser] = useState<User | null>(null);
  const [authChecked, setAuthChecked] = useState(!cloudReady);
  const [authBusy, setAuthBusy] = useState(false);
  const [profileSyncing, setProfileSyncing] = useState(false);
  const [cloudProfile, setCloudProfile] = useState<UserProfile | null>(null);
  const [cloudHistory, setCloudHistory] = useState<MatchHistoryEntry[]>([]);

  // Isolated Guest Mode local state
  const [guestProfile, setGuestProfile] = useState<UserProfile>(() => loadLocalProfile());
  const [guestHistory, setGuestHistory] = useState<MatchHistoryEntry[]>(() => loadLocalHistory());
  const [localTournaments, setLocalTournaments] = useState<TournamentDoc[]>(() => loadLocalTournaments());
  const [localBrackets, setLocalBrackets] = useState<Record<string, BracketMatchDoc[]>>(() => loadLocalBrackets());

  const [activeMode, setActiveMode] = useState<GameMode>('AI_INTERMEDIATE');
  const [activeRoom, setActiveRoom] = useState<MatchRoom | null>(null);
  const [matchKey, setMatchKey] = useState(0);
  const [matchmakingMode, setMatchmakingMode] = useState<'QUICK' | 'PRIVATE' | 'RANKED'>('QUICK');
  const [toast, setToast] = useState<string | null>(null);

  const isSignedInCloud = Boolean(cloudUser);
  const profile = isSignedInCloud && cloudProfile ? cloudProfile : guestProfile;
  const history = isSignedInCloud ? cloudHistory : guestHistory;

  const showToast = useCallback((msg: string) => {
    setToast(msg);
    window.setTimeout(() => {
      setToast((cur) => (cur === msg ? null : cur));
    }, 3200);
  }, []);

  // Preload all 12 geometric 3D chess piece assets upfront
  useEffect(() => {
    preloadChessPieceAssets();
  }, []);

  // Complete any pending mobile Google Sign-In redirect and subscribe to Firebase Auth
  useEffect(() => {
    if (!cloudReady) {
      setAuthChecked(true);
      return;
    }
    let active = true;
    completeGoogleRedirectSignIn().catch((err) => {
      if (active) {
        showToast(err instanceof Error ? err.message : 'Google Sign-In redirect failed.');
      }
    });
    const unsub = subscribeAuth((user) => {
      if (!active) return;
      setCloudUser(user);
      setAuthChecked(true);
      if (!user) {
        setCloudProfile(null);
        setCloudHistory([]);
        setProfileSyncing(false);
      }
    });
    return () => {
      active = false;
      unsub();
    };
  }, [cloudReady, showToast]);

  // Load or create cloud profile WITHOUT ever overwriting an existing Android account
  useEffect(() => {
    if (!cloudReady || !cloudUser) return;
    const uid = cloudUser.uid;
    let active = true;
    let unsubProfile: (() => void) | null = null;
    let unsubHistory: (() => void) | null = null;

    setProfileSyncing(true);
    ensureCloudUserProfile(cloudUser)
      .then((loaded) => {
        if (!active) return;
        setCloudProfile(loaded);
        setProfileSyncing(false);
        unsubProfile = subscribeCloudProfile(
          uid,
          (snapProfile) => {
            if (active && snapProfile) setCloudProfile(snapProfile);
          },
          (msg) => showToast(`Profile sync error: ${msg}`)
        );
        unsubHistory = subscribeCloudHistory(
          uid,
          (entries) => {
            if (active) setCloudHistory(entries);
          },
          (msg) => showToast(`History sync error: ${msg}`)
        );
      })
      .catch((err) => {
        if (!active) return;
        setProfileSyncing(false);
        showToast(err instanceof Error ? err.message : 'Could not load cloud profile.');
      });

    return () => {
      active = false;
      unsubProfile?.();
      unsubHistory?.();
    };
  }, [cloudReady, cloudUser, showToast]);

  const handleUpdateName = useCallback(
    (rawName: string) => {
      const safeName = sanitizeDisplayName(rawName);
      if (isSignedInCloud && cloudUser) {
        setCloudProfile((prev) => (prev ? { ...prev, displayName: safeName } : prev));
        updateCloudDisplayName(cloudUser.uid, safeName)
          .then(() => showToast('Display name synced to your account.'))
          .catch((err) => showToast(err instanceof Error ? err.message : 'Failed to update name.'));
        return;
      }
      setGuestProfile((prev) => {
        const next: UserProfile = { ...prev, displayName: safeName };
        saveLocalProfile(next);
        return next;
      });
    },
    [isSignedInCloud, cloudUser, showToast]
  );

  const handleUpdateSettings = useCallback(
    (patch: Partial<UserProfile>) => {
      if (isSignedInCloud && cloudUser) {
        setCloudProfile((prev) => (prev ? { ...prev, ...patch } : prev));
        updateCloudSettings(cloudUser.uid, patch).catch((err) =>
          showToast(err instanceof Error ? err.message : 'Failed to save settings.')
        );
        return;
      }
      setGuestProfile((prev) => {
        const next: UserProfile = { ...prev, ...patch };
        saveLocalProfile(next);
        return next;
      });
    },
    [isSignedInCloud, cloudUser, showToast]
  );

  const handleSignIn = async () => {
    if (!cloudReady) {
      showToast(`Add Firebase Web env vars (${missingEnvKeys.join(', ')}) to enable Google Sign-In.`);
      return;
    }
    setAuthBusy(true);
    try {
      const user = await signInWithGoogleWeb();
      if (user) {
        showToast('Signed in with Google! Syncing your Royalemate account…');
      }
    } catch (e) {
      showToast(e instanceof Error ? e.message : 'Sign-in failed.');
    } finally {
      setAuthBusy(false);
    }
  };

  const handleSignOut = async () => {
    setAuthBusy(true);
    try {
      await signOutWeb();
      setCloudUser(null);
      setCloudProfile(null);
      setCloudHistory([]);
      showToast('Signed out. Switched to Guest Mode.');
    } catch (e) {
      showToast(e instanceof Error ? e.message : 'Sign-out failed.');
    } finally {
      setAuthBusy(false);
    }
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
      const modeMeta = GAME_MODE_META[payload.mode];
      const score = payload.result === 'WIN' ? 1 : payload.result === 'DRAW' ? 0.5 : 0;
      const isRanked = modeMeta.isRanked;
      const delta = isRanked
        ? Math.max(-100, Math.min(100, calculateEloDelta(profile.rating, payload.opponentRating, score)))
        : 0;
      const spGain = computeSeasonPointsGain(payload.result, isRanked, modeMeta.isOnline);

      if (isSignedInCloud && cloudUser && cloudProfile) {
        recordCloudMatchResult(cloudProfile, payload)
          .then(({ nextProfile }) => {
            setCloudProfile(nextProfile);
          })
          .catch((err) => {
            showToast(err instanceof Error ? err.message : 'Could not sync match result.');
          });
        return isRanked ? delta : null;
      }

      // Guest Mode: isolated local storage only
      setGuestProfile((prev) => {
        const nextRating = Math.max(400, prev.rating + delta);
        const next: UserProfile = {
          ...prev,
          rating: nextRating,
          tier: rankTierForRating(nextRating).id,
          wins: prev.wins + (payload.result === 'WIN' ? 1 : 0),
          losses: prev.losses + (payload.result === 'LOSS' ? 1 : 0),
          draws: prev.draws + (payload.result === 'DRAW' ? 1 : 0),
          seasonPoints: prev.seasonPoints + spGain,
        };
        saveLocalProfile(next);
        return next;
      });

      const entry: MatchHistoryEntry = {
        id: `m_${Date.now()}`,
        userId: guestProfile.userId,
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
      setGuestHistory((prev) => {
        const next = [entry, ...prev].slice(0, 60);
        saveLocalHistory(next);
        return next;
      });
      return isRanked ? delta : null;
    },
    [profile.rating, isSignedInCloud, cloudUser, cloudProfile, guestProfile.userId, showToast]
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
              isSignedInCloud={isSignedInCloud}
              profileSyncing={profileSyncing || !authChecked}
              onOpenProfile={() => setRoute('PROFILE')}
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
              missingEnvKeys={missingEnvKeys}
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
              authBusy={authBusy}
              profileSyncing={profileSyncing || !authChecked}
              cloudEmail={cloudUser?.email ?? profile.email ?? null}
              missingEnvKeys={missingEnvKeys}
              onUpdateName={handleUpdateName}
              onOpenHistory={() => setRoute('HISTORY')}
              onOpenSettings={() => setRoute('SETTINGS')}
              onSignIn={handleSignIn}
              onSignOut={handleSignOut}
            />
          )}

          {route === 'HISTORY' && (
            <MatchHistoryScreen
              entries={history}
              isSignedInCloud={isSignedInCloud}
              onBack={() => setRoute('PROFILE')}
            />
          )}

          {route === 'SETTINGS' && (
            <SettingsScreen
              profile={profile}
              isSignedInCloud={isSignedInCloud}
              onUpdate={handleUpdateSettings}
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
