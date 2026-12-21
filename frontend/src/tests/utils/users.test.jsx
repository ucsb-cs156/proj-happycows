import { renderHook, waitFor } from "@testing-library/react";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import { QueryClient, QueryClientProvider } from "react-query";
import {
  useMakeInstructor,
  useRemoveInstructor,
  useRestoreUser,
  useSuspendUser,
} from "main/utils/users";
import { act } from "react";
import { vi } from "vitest";

vi.mock("react-router");

describe("utils/users tests", () => {
  describe("suspendUser tests", () => {
    var axiosMock;
    beforeEach(() => {
      vi.spyOn(console, "error").mockImplementation();
      axiosMock = new AxiosMockAdapter(axios);
      queryClient.prefetchQuery("users", async () => {
        return [];
      });
    });

    afterEach(() => {
      axiosMock.restore();
      console.error.mockRestore();
    });

    const queryClient = new QueryClient();
    const wrapper = ({ children }) => (
      <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
    );

    test("suspendUser posts to correct endpoint on successful request", async () => {
      axiosMock
        .onPost("/api/admin/users/suspend")
        .reply(200, "User with id 1 suspended");

      const userCell = { row: { values: { id: 1 } } };
      const { result } = renderHook(() => useSuspendUser(), {
        wrapper,
      });

      act(() => {
        result.current.mutate(userCell);
      });

      await waitFor(() => expect(result.current.isSuccess).toBe(true));
      const queryState = queryClient.getQueryState("users");
      expect(queryState).toBeDefined();
      expect(result.current.data).toEqual("User with id 1 suspended");
      expect(axiosMock.history.post[0].params).toEqual({ userId: 1 });
    });
  });

  describe("restoreUser tests", () => {
    var axiosMock;
    beforeEach(() => {
      vi.spyOn(console, "error").mockImplementation();
      axiosMock = new AxiosMockAdapter(axios);
      queryClient.prefetchQuery("users", async () => {
        return [];
      });
    });

    afterEach(() => {
      axiosMock.restore();
      console.error.mockRestore();
    });

    const queryClient = new QueryClient();
    const wrapper = ({ children }) => (
      <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
    );

    test("restoreUser posts to correct endpoint on success request", async () => {
      axiosMock
        .onPost("/api/admin/users/restore")
        .reply(200, "User with id 1 restored");

      const userCell = { row: { values: { id: 1 } } };
      const { result } = renderHook(() => useRestoreUser(), {
        wrapper,
      });

      act(() => {
        result.current.mutate(userCell);
      });

      await waitFor(() => expect(result.current.isSuccess).toBe(true));
      const queryState = queryClient.getQueryState("users");
      expect(queryState).toBeDefined();
      expect(result.current.data).toEqual("User with id 1 restored");
      expect(axiosMock.history.post[0].params).toEqual({ userId: 1 });
    });
  });

  describe("instructor role tests", () => {
    const axiosMock = new AxiosMockAdapter(axios);

    afterAll(() => {
      axiosMock.restore();
    });

    test.each([
      [useMakeInstructor, "makeInstructor", "is now an instructor"],
      [useRemoveInstructor, "removeInstructor", "is no longer an instructor"],
    ])("%o posts to %s", async (useChangeRole, path, message) => {
      axiosMock.resetHistory();
      axiosMock
        .onPost(`/api/admin/users/${path}`)
        .reply(200, { message: `User with id 1 ${message}` });
      const queryClient = new QueryClient();
      const wrapper = ({ children }) => (
        <QueryClientProvider client={queryClient}>
          {children}
        </QueryClientProvider>
      );
      const { result } = renderHook(() => useChangeRole(), { wrapper });

      act(() => {
        result.current.mutate({ row: { values: { id: 1 } } });
      });

      await waitFor(() => expect(result.current.isSuccess).toBe(true));
      expect(axiosMock.history.post).toHaveLength(1);
      expect(axiosMock.history.post[0].url).toBe(`/api/admin/users/${path}`);
      expect(axiosMock.history.post[0].params).toEqual({ userId: 1 });
    });
  });
});
