import { renderHook, waitFor } from "@testing-library/react";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import { QueryClient, QueryClientProvider } from "react-query";
import {
  findDecision,
  useMyConsentDecisions,
} from "main/utils/consentDecisions";
import { consentFixtures } from "fixtures/consentFixtures";

describe("utils/consentDecisions", () => {
  const { decisions } = consentFixtures;
  const axiosMock = new AxiosMockAdapter(axios);

  beforeEach(() => {
    axiosMock.reset();
    axiosMock.onGet("/api/consent-decisions/mine").reply(200, decisions);
    queryClient = new QueryClient();
  });

  let queryClient;

  const renderDecisions = (options) =>
    renderHook(() => useMyConsentDecisions(options), {
      wrapper: ({ children }) => (
        <QueryClientProvider client={queryClient}>
          {children}
        </QueryClientProvider>
      ),
    });

  test("loads the player's own decisions", async () => {
    const { result } = renderDecisions();

    await waitFor(() => expect(result.current.data).toEqual(decisions));
    expect(axiosMock.history.get[0].url).toBe("/api/consent-decisions/mine");
    // the page that records a decision adds it here
    expect(queryClient.getQueryData(["/api/consent-decisions/mine"])).toEqual(
      decisions,
    );
  });

  test("can wait before loading them", async () => {
    const { result } = renderDecisions({ enabled: false });

    await new Promise((resolve) => setTimeout(resolve, 50));
    expect(result.current.data).toBeUndefined();
    expect(axiosMock.history.get).toHaveLength(0);
  });

  test("finds the newest decision about a briefing in a game", () => {
    expect(findDecision(decisions, "12", 8)).toBe(decisions[0]);
    expect(findDecision(decisions, 12, 8)).toBe(decisions[0]);
  });

  test("finds no decision about another briefing or another game", () => {
    expect(findDecision(decisions, 12, 9)).toBeUndefined();
    expect(findDecision(decisions, 13, 8)).toBeUndefined();
    expect(findDecision(undefined, 12, 8)).toBeUndefined();
    expect(findDecision([{ gameId: 12 }], 12, 8)).toBeUndefined();
  });
});
