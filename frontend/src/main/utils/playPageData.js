import { useBackend } from "main/utils/useBackend";

// PlayPage shows the logged-in user's own farm. AdminViewPlayPage shows an
// admin somebody else's farm. The backend has separate endpoints for the two,
// and this file is the only place that chooses between them:
//
// - with no userId, it asks for the farm of whoever is logged in
// - with a userId, it asks for that farmer, which only admins may do

// How often an open play page checks for changes made by the milk and health
// jobs, so that Farm Stats, the cow picture and the herds all stay current.
export const PLAY_PAGE_REFRESH_MS = 10000;

// The params are part of the query key, so that one farmer's data is never
// shown on another farmer's page.
const farmRequest = ({ ownUrl, adminUrl, gameId, userId }) => {
  const isOwnFarm = userId === undefined;
  const url = isOwnFarm ? ownUrl : adminUrl;
  const params = isOwnFarm ? { gameId } : { gameId, userId };
  return {
    queryKey: [url, params],
    // Stryker disable next-line StringLiteral: Axios treats an empty method as GET too.
    axiosParameters: { method: "GET", url, params },
  };
};

export function useFarmer({ gameId, userId }) {
  const { queryKey, axiosParameters } = farmRequest({
    ownUrl: "/api/farmer/forcurrentuser",
    adminUrl: "/api/farmer",
    gameId,
    userId,
  });
  const query = useBackend(queryKey, axiosParameters, undefined, {
    // Only poll once the farmer has loaded, so a failed load (e.g. not
    // enrolled) doesn't repeat its error toast every 10 seconds.
    refetchInterval: (data) => Boolean(data) && PLAY_PAGE_REFRESH_MS,
  });
  return { ...query, queryKey };
}

export function useHerds({ gameId, userId, enabled }) {
  const { queryKey, axiosParameters } = farmRequest({
    ownUrl: "/api/herds/forcurrentuser",
    adminUrl: "/api/herds",
    gameId,
    userId,
  });
  const query = useBackend(queryKey, axiosParameters, undefined, {
    enabled,
    retry: false,
    refetchInterval: PLAY_PAGE_REFRESH_MS,
  });
  return { ...query, queryKey };
}

// The parts of the page that are the same for every farmer in the game.
// Where the game that the play page shows is kept
export const gamePlusKey = (gameId) => [`/api/game/plus?id=${gameId}`];

export function useGameForPlayPage({ gameId }) {
  // Stryker disable all
  const { data: gamePlus } = useBackend(gamePlusKey(gameId), {
    method: "GET",
    url: "/api/game/plus",
    params: {
      id: gameId,
    },
  });

  const { data: currentAnnouncements } = useBackend(
    [`/api/announcements/current?gameId=${gameId}`],
    {
      method: "GET",
      url: "/api/announcements/current",
      params: {
        gameId: gameId,
      },
    },
  );
  // Stryker restore all

  return { gamePlus, currentAnnouncements };
}
