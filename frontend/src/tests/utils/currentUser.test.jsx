import { renderHook, waitFor } from "@testing-library/react";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import mockConsole from "tests/testutils/mockConsole";
import { act } from "react";
import { QueryClient, QueryClientProvider } from "react-query";
import { useNavigate } from "react-router";
import {
  useCurrentUser,
  useLogout,
  hasRole,
  canManageCourses,
  isInstructorOnly,
} from "main/utils/currentUser";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";
import { vi } from "vitest";

import {
  apiCurrentUserFixtures,
  currentUserFixtures,
} from "fixtures/currentUserFixtures";

vi.mock("react-router");
const { MemoryRouter } = await vi.importActual("react-router");

describe("utils/currentUser tests", () => {
  describe("useCurrentUser tests", () => {
    let axiosMock;

    afterEach(() => {
      axiosMock?.restore();
    });

    test("useCurrentUser retrieves initial data", async () => {
      const queryClient = new QueryClient({
        defaultOptions: {
          queries: {
            retry: false,
            staleTime: Infinity,
          },
        },
      });
      const wrapper = ({ children }) => (
        <QueryClientProvider client={queryClient}>
          {children}
        </QueryClientProvider>
      );

      axiosMock = new AxiosMockAdapter(axios);
      axiosMock.onGet("/api/currentUser").timeout();
      axiosMock
        .onGet("/api/systemInfo")
        .reply(200, systemInfoFixtures.showingNeither);

      const { result } = renderHook(() => useCurrentUser(), {
        wrapper,
      });
      await waitFor(() => result.current.isSuccess);

      expect(result.current.data.loggedIn).toBe(false);
      expect(result.current.data.root).toBe(null);

      const queryState = queryClient.getQueryState("/api/currentUser");
      expect(queryState).toBeDefined();
    });

    test("useCurrentUser retrieves data from API", async () => {
      const queryClient = new QueryClient({
        defaultOptions: {
          queries: {
            retry: false,
          },
        },
      });
      const wrapper = ({ children }) => (
        <QueryClientProvider client={queryClient}>
          {children}
        </QueryClientProvider>
      );

      axiosMock = new AxiosMockAdapter(axios);
      axiosMock
        .onGet("/api/currentUser")
        .reply(200, apiCurrentUserFixtures.userOnly);
      axiosMock
        .onGet("/api/systemInfo")
        .reply(200, systemInfoFixtures.showingNeither);

      const { result } = renderHook(() => useCurrentUser(), {
        wrapper,
      });

      await waitFor(() => {
        expect(result.current.isFetched).toBe(true);
      });

      expect(result.current.data.loggedIn).toBe(true);
      expect(result.current.data.root).toBeTruthy();

      queryClient.clear();
    });

    test("useCurrentUser when API unreachable", async () => {
      const queryClient = new QueryClient({
        defaultOptions: {
          queries: {
            retry: false,
          },
        },
      });
      const wrapper = ({ children }) => (
        <QueryClientProvider client={queryClient}>
          {children}
        </QueryClientProvider>
      );

      axiosMock = new AxiosMockAdapter(axios);
      axiosMock.onGet("/api/currentUser").reply(404);

      const restoreConsole = mockConsole();
      const { result } = renderHook(() => useCurrentUser(), {
        wrapper,
      });

      await waitFor(() => {
        expect(result.current.isFetched).toBe(true);
      });

      expect(console.error).toHaveBeenCalled();
      const errorMessage = console.error.mock.calls[0][0];
      expect(errorMessage).toMatch(/Error invoking axios.get:/);
      restoreConsole();

      await waitFor(() =>
        expect(result.current.data).toEqual({ loggedIn: false, root: null }),
      );
      queryClient.clear();
    });

    test("useCurrentUser handles missing roles correctly", async () => {
      const queryClient = new QueryClient({
        defaultOptions: {
          queries: {
            retry: false,
          },
        },
      });
      const wrapper = ({ children }) => (
        <QueryClientProvider client={queryClient}>
          {children}
        </QueryClientProvider>
      );

      const apiResult = apiCurrentUserFixtures.missingRolesToTestErrorHandling;
      axiosMock = new AxiosMockAdapter(axios);
      axiosMock.onGet("/api/currentUser").reply(200, apiResult);

      const restoreConsole = mockConsole();
      const { result } = renderHook(() => useCurrentUser(), {
        wrapper,
      });

      await waitFor(() => {
        expect(result.current.isFetched).toBe(true);
      });

      expect(console.error).toHaveBeenCalled();
      const errorMessage = console.error.mock.calls[0][0];
      expect(errorMessage).toMatch(/Error getting roles: /);
      restoreConsole();

      let expectedResult = {
        loggedIn: true,
        root: { ...apiResult, rolesList: ["ERROR_GETTING_ROLES"] },
      };
      await waitFor(() => expect(result.current.data).toEqual(expectedResult));
      queryClient.clear();
    });
  });

  describe("useLogout tests", () => {
    test("useLogout", async () => {
      const queryClient = new QueryClient();
      const wrapper = ({ children }) => (
        <QueryClientProvider client={queryClient}>
          <MemoryRouter>{children}</MemoryRouter>
        </QueryClientProvider>
      );

      var axiosMock = new AxiosMockAdapter(axios);
      axiosMock.onPost("/logout").reply(200);

      const navigateSpy = vi.fn();
      useNavigate.mockImplementation(() => navigateSpy);

      const resetQueriesSpy = vi.spyOn(queryClient, "resetQueries");

      const { result } = renderHook(() => useLogout(), { wrapper });

      act(() => {
        expect(useNavigate).toHaveBeenCalled();
        result.current.mutate();
      });
      await waitFor(() => expect(navigateSpy).toHaveBeenCalledWith("/"));

      await waitFor(() =>
        expect(resetQueriesSpy).toHaveBeenCalledWith("/api/currentUser", {
          exact: true,
        }),
      );

      queryClient.clear();
    });
  });
  describe("hasRole tests", () => {
    test('hasRole(x,"ROLE_ADMIN") return falsy when currentUser ill-defined', async () => {
      expect(hasRole(null, "ROLE_ADMIN")).toBeFalsy();
      expect(hasRole({}, "ROLE_ADMIN")).toBeFalsy();
      expect(hasRole({ loggedIn: null }, "ROLE_ADMIN")).toBeFalsy();
      expect(hasRole({ loggedIn: true }, "ROLE_ADMIN")).toBeFalsy();
      expect(hasRole({ loggedIn: true, root: null }, "ROLE_ADMIN")).toBeFalsy();
      expect(hasRole({ loggedIn: true, root: {} }, "ROLE_ADMIN")).toBeFalsy();
      expect(
        hasRole({ loggedIn: true, root: { rolesList: null } }, "ROLE_ADMIN"),
      ).toBeFalsy();
    });

    test('hasRole(x,"ROLE_ADMIN") returns correct values when currentUser properly defined', async () => {
      expect(
        hasRole({ loggedIn: true, root: { rolesList: [] } }, "ROLE_ADMIN"),
      ).toBeFalsy();
      expect(
        hasRole(
          { loggedIn: true, root: { rolesList: ["ROLE_USER"] } },
          "ROLE_ADMIN",
        ),
      ).toBeFalsy();
      expect(
        hasRole(
          { loggedIn: true, root: { rolesList: ["ROLE_USER", "ROLE_ADMIN"] } },
          "ROLE_ADMIN",
        ),
      ).toBeTruthy();
    });
  });

  describe("canManageCourses tests", () => {
    test("admins and instructors can manage courses", () => {
      expect(canManageCourses(currentUserFixtures.adminUser)).toBe(true);
      expect(canManageCourses(currentUserFixtures.instructorUser)).toBe(true);
    });

    test("other users cannot manage courses", () => {
      expect(canManageCourses(currentUserFixtures.userOnly)).toBeFalsy();
      expect(canManageCourses(currentUserFixtures.notLoggedIn)).toBeFalsy();
      expect(canManageCourses(null)).toBeFalsy();
    });
  });

  describe("isInstructorOnly tests", () => {
    test("is true for an instructor who is not an admin", () => {
      expect(isInstructorOnly(currentUserFixtures.instructorUser)).toBe(true);
    });

    test("is false for an admin who is also an instructor", () => {
      const admin = currentUserFixtures.adminUser;
      const rolesList = [...admin.root.rolesList, "ROLE_INSTRUCTOR"];

      expect(
        isInstructorOnly({ ...admin, root: { ...admin.root, rolesList } }),
      ).toBe(false);
    });

    test("is false for everybody else", () => {
      expect(isInstructorOnly(currentUserFixtures.adminUser)).toBeFalsy();
      expect(isInstructorOnly(currentUserFixtures.userOnly)).toBeFalsy();
      expect(isInstructorOnly(null)).toBeFalsy();
    });
  });
});
