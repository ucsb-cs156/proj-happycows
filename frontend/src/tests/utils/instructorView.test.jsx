import { renderHook, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "react-query";
import { MemoryRouter } from "react-router";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import {
  apiCurrentUserFixtures,
  currentUserFixtures,
} from "fixtures/currentUserFixtures";
import {
  useAdminView,
  useInstructorView,
  useOwnOnlyParams,
  useViewPath,
} from "main/utils/instructorView";

// See issue #500
describe("the instructor view", () => {
  const axiosMock = new AxiosMockAdapter(axios);

  const adminAndInstructor = {
    ...apiCurrentUserFixtures.adminUser,
    roles: [
      ...apiCurrentUserFixtures.adminUser.roles,
      { authority: "ROLE_INSTRUCTOR" },
    ],
  };

  // Renders the hook on a page at this address, for this user from the server
  const renderAt = (hook, path, user) => {
    axiosMock.reset();
    axiosMock.onGet("/api/currentUser").reply(200, user);
    return renderHook(hook, {
      wrapper: ({ children }) => (
        <QueryClientProvider client={new QueryClient()}>
          <MemoryRouter initialEntries={[path]}>{children}</MemoryRouter>
        </QueryClientProvider>
      ),
    });
  };

  // Waits until the current user has loaded, and returns what the hook says
  const viewOf = async (hook, path, user) => {
    // every user here is an admin or an instructor, so one of the two is
    // true once the user has loaded
    const { result } = renderAt(
      () => {
        const value = hook();
        const adminView = useAdminView();
        const instructorView = useInstructorView();
        return { value, loaded: adminView || instructorView };
      },
      path,
      user,
    );
    await waitFor(() =>
      expect(axiosMock.history.get.length).toBeGreaterThan(0),
    );
    await waitFor(() => expect(result.current.loaded).toBe(true));
    return result.current.value;
  };

  test.each([
    [
      "an admin under /instructor/",
      "/instructor/listgamev2",
      apiCurrentUserFixtures.adminUser,
      true,
    ],
    [
      "an admin under /admin/",
      "/admin/listgamev2",
      apiCurrentUserFixtures.adminUser,
      false,
    ],
    [
      "an admin who is an instructor under /admin/",
      "/admin/listgamev2",
      adminAndInstructor,
      false,
    ],
    [
      "an instructor under /admin/",
      "/admin/listgamev2",
      apiCurrentUserFixtures.instructorUser,
      true,
    ],
    [
      "an instructor under /instructor/",
      "/instructor/jobs",
      apiCurrentUserFixtures.instructorUser,
      true,
    ],
  ])("%s: instructor view is %s", async (_name, path, user, expected) => {
    expect(await viewOf(() => useInstructorView(), path, user)).toBe(expected);
    expect(await viewOf(() => useAdminView(), path, user)).toBe(
      !expected && user !== apiCurrentUserFixtures.instructorUser,
    );
    expect(await viewOf(() => useOwnOnlyParams(), path, user)).toEqual(
      expected ? { ownOnly: true } : {},
    );
  });

  test("an address that only looks like the instructor view isn't", async () => {
    expect(
      await viewOf(
        () => useInstructorView(),
        "/instructors",
        apiCurrentUserFixtures.adminUser,
      ),
    ).toBe(false);
  });

  test("a user given as an argument counts instead of the one from the server", () => {
    const { result } = renderAt(
      () => [
        useInstructorView(currentUserFixtures.instructorUser),
        useAdminView(currentUserFixtures.adminUser),
        useAdminView(currentUserFixtures.instructorUser),
      ],
      "/admin/listcourses",
      apiCurrentUserFixtures.userOnly,
    );

    expect(result.current).toEqual([true, true, false]);
  });

  test.each([
    ["/instructor/listgamev2", "/admin/editgame/5", "/instructor/editgame/5"],
    [
      "/instructor/listgamev2",
      "/api/gamestats/download",
      "/api/gamestats/download",
    ],
    ["/admin/listgamev2", "/admin/editgame/5", "/admin/editgame/5"],
    ["/instructors", "/admin/editgame/5", "/admin/editgame/5"],
  ])("on %s, %s leads to %s", (page, path, expected) => {
    const { result } = renderAt(
      () => useViewPath(),
      page,
      apiCurrentUserFixtures.adminUser,
    );

    expect(result.current(path)).toBe(expected);
  });
});
