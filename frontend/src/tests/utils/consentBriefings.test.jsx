import { renderHook, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "react-query";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import { useDescribeGame } from "main/utils/consentBriefings";

describe("useDescribeGame", () => {
  test("says nothing about a game until the games have loaded", async () => {
    const axiosMock = new AxiosMockAdapter(axios);
    let sendGames;
    axiosMock.onGet("/api/game/all").reply(
      () =>
        new Promise((resolve) => {
          sendGames = () =>
            resolve([
              200,
              [{ id: 12, name: "Chem Cows", consentBriefingId: 8 }],
            ]);
        }),
    );
    const { result } = renderHook(() => useDescribeGame(), {
      wrapper: ({ children }) => (
        <QueryClientProvider client={new QueryClient()}>
          {children}
        </QueryClientProvider>
      ),
    });

    expect(result.current({ id: 8, gameId: 12 })).toBe("");
    expect(result.current({ id: 8, gameId: null })).toBe("None");

    await waitFor(() => expect(sendGames).toBeDefined());
    sendGames();
    await waitFor(() =>
      expect(result.current({ id: 8, gameId: 12 })).toBe("Chem Cows (active)"),
    );
    expect(result.current({ id: 7, gameId: 12 })).toBe(
      "Chem Cows (not active)",
    );
    expect(result.current({ id: 8, gameId: 13 })).toBe("Game 13 (deleted)");
  });
});
