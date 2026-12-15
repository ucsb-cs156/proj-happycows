import { renderHook, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "react-query";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import { vi } from "vitest";
import {
  PLAY_PAGE_REFRESH_MS,
  useFarmer,
  useHerds,
} from "main/utils/playPageData";

vi.mock("react-toastify", async () => ({
  ...(await vi.importActual("react-toastify")),
  toast: { error: vi.fn() },
}));

describe("playPageData", () => {
  const axiosMock = new AxiosMockAdapter(axios);
  let queryClient;

  const wrapper = ({ children }) => (
    <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
  );

  const requests = () =>
    axiosMock.history.get.map(({ url, params }) => ({ url, params }));

  // The options that react-query is using for the only query in the cache.
  const queryOptions = () =>
    queryClient.getQueryCache().getAll()[0].observers[0].options;

  beforeEach(() => {
    axiosMock.reset();
    queryClient = new QueryClient({
      defaultOptions: { queries: { retry: 2, retryDelay: 0 } },
    });
    vi.spyOn(console, "error").mockImplementation(() => {});
  });

  afterEach(() => {
    queryClient.clear();
    vi.restoreAllMocks();
  });

  describe.each([
    ["useFarmer", useFarmer, "/api/farmer/forcurrentuser", "/api/farmer"],
    ["useHerds", useHerds, "/api/herds/forcurrentuser", "/api/herds"],
  ])("%s", (_name, useHook, ownUrl, adminUrl) => {
    test("asks for the logged-in user's own farm when there is no userId", async () => {
      axiosMock.onGet(ownUrl).reply(200, { mine: true });

      const { result } = renderHook(
        () => useHook({ gameId: 7, enabled: true }),
        { wrapper },
      );

      await waitFor(() => expect(result.current.data).toEqual({ mine: true }));
      expect(requests()).toEqual([{ url: ownUrl, params: { gameId: 7 } }]);
      expect(result.current.queryKey).toEqual([ownUrl, { gameId: 7 }]);
    });

    test("uses the admin endpoint when there is a userId", async () => {
      axiosMock.onGet(adminUrl).reply(200, { mine: false });

      const { result } = renderHook(
        () => useHook({ gameId: 7, userId: 42, enabled: true }),
        { wrapper },
      );

      await waitFor(() => expect(result.current.data).toEqual({ mine: false }));
      expect(requests()).toEqual([
        { url: adminUrl, params: { gameId: 7, userId: 42 } },
      ]);
      expect(result.current.queryKey).toEqual([
        adminUrl,
        { gameId: 7, userId: 42 },
      ]);
    });

    test("never gives one farmer's data for another farmer", async () => {
      axiosMock
        .onGet(adminUrl, { params: { gameId: 7, userId: 42 } })
        .reply(200, { farmer: 42 });
      axiosMock
        .onGet(adminUrl, { params: { gameId: 7, userId: 43 } })
        .reply(200, { farmer: 43 });

      const { result, rerender } = renderHook(
        ({ userId }) => useHook({ gameId: 7, userId, enabled: true }),
        { wrapper, initialProps: { userId: 42 } },
      );
      await waitFor(() => expect(result.current.data).toEqual({ farmer: 42 }));

      rerender({ userId: 43 });
      expect(result.current.data).toBeUndefined();
      await waitFor(() => expect(result.current.data).toEqual({ farmer: 43 }));
    });
  });

  test("the play page refreshes every ten seconds", () => {
    expect(PLAY_PAGE_REFRESH_MS).toBe(10000);
  });

  test("useFarmer refreshes only after the farmer has loaded", async () => {
    axiosMock.onGet("/api/farmer").reply(200, { userId: 42 });

    const { result } = renderHook(() => useFarmer({ gameId: 7, userId: 42 }), {
      wrapper,
    });
    await waitFor(() => expect(result.current.isSuccess).toBe(true));

    const { refetchInterval } = queryOptions();
    expect(refetchInterval({ userId: 42 })).toBe(PLAY_PAGE_REFRESH_MS);
    expect(refetchInterval(undefined)).toBe(false);
  });

  test("useHerds refreshes on the same schedule", async () => {
    axiosMock.onGet("/api/herds").reply(200, []);

    const { result } = renderHook(
      () => useHerds({ gameId: 7, userId: 42, enabled: true }),
      { wrapper },
    );
    await waitFor(() => expect(result.current.isSuccess).toBe(true));

    expect(queryOptions().refetchInterval).toBe(PLAY_PAGE_REFRESH_MS);
  });

  test("useHerds sends nothing until it is enabled", async () => {
    axiosMock.onGet("/api/herds").reply(200, []);

    const { result, rerender } = renderHook(
      ({ enabled }) => useHerds({ gameId: 7, userId: 42, enabled }),
      { wrapper, initialProps: { enabled: false } },
    );
    expect(result.current.isIdle).toBe(true);
    expect(requests()).toEqual([]);

    rerender({ enabled: true });
    await waitFor(() => expect(result.current.data).toEqual([]));
  });

  test("useHerds does not retry by itself, because the page has a Retry button", async () => {
    axiosMock.onGet("/api/herds").reply(500, {});

    const { result } = renderHook(
      () => useHerds({ gameId: 7, userId: 42, enabled: true }),
      { wrapper },
    );
    await waitFor(() => expect(result.current.isError).toBe(true));
    expect(requests()).toHaveLength(1);
  });
});
