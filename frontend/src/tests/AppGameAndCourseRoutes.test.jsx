import { render, screen } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "react-query";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import App from "../App";
import { vi } from "vitest";

vi.mock("main/pages/AdminCreateGamePage", () => ({
  default: () => "create-game",
}));
vi.mock("main/pages/AdminListGamePageV2", () => ({
  default: () => "list-games",
}));
vi.mock("main/pages/AdminEditGamePage", () => ({ default: () => "edit-game" }));
vi.mock("main/pages/AdminChatPage", () => ({ default: () => "chat" }));
vi.mock("main/pages/DashboardPage", () => ({ default: () => "dashboard" }));
vi.mock("main/pages/AdminViewPlayPage", () => ({ default: () => "play" }));
vi.mock("main/pages/AdminFarmerActivityPage", () => ({
  default: () => "farmer-activity",
}));
vi.mock("main/pages/AdminGameActivityPage", () => ({
  default: () => "game-activity",
}));
vi.mock("main/pages/AdminAnnouncementsPage", () => ({
  default: () => "announcements",
}));
vi.mock("main/pages/AdminCreateAnnouncementsPage", () => ({
  default: () => "create-announcement",
}));
vi.mock("main/pages/AdminEditAnnouncementsPage", () => ({
  default: () => "edit-announcement",
}));
vi.mock("main/pages/AdminCoursesIndexPage", () => ({
  default: () => "list-courses",
}));
vi.mock("main/pages/AdminCoursesCreatePage", () => ({
  default: () => "create-course",
}));
vi.mock("main/pages/AdminCoursesEditPage", () => ({
  default: () => "edit-course",
}));
vi.mock("main/pages/InstructorAdminShowPage", () => ({
  default: () => "course",
}));
vi.mock("main/pages/NotFoundPage", () => ({ default: () => "not-found" }));

// The pages for games and courses are at /admin/... and, in the instructor
// view, at /instructor/... (#500), for instructors and admins alike.
describe("Game and course routes", () => {
  const axiosMock = new AxiosMockAdapter(axios);

  const pages = [
    ["creategame", "create-game"],
    ["listgamev2", "list-games"],
    ["editgame/3", "edit-game"],
    ["chat/3", "chat"],
    ["dashboard/3", "dashboard"],
    ["play/3/user/4", "play"],
    ["farmeractivity/3/user/4", "farmer-activity"],
    ["gameactivity/3", "game-activity"],
    ["announcements/3", "announcements"],
    ["announcements/3/create", "create-announcement"],
    ["announcements/3/edit/5", "edit-announcement"],
    ["listcourses", "list-courses"],
    ["createcourses", "create-course"],
    ["editcourses/2", "edit-course"],
    ["courses/2", "course"],
  ];

  const routes = ["/admin/", "/instructor/"].flatMap((prefix) =>
    pages.map(([path, page]) => [prefix + path, page]),
  );

  const renderAppAs = (user, path) => {
    axiosMock.reset();
    axiosMock.onGet("/api/currentUser").reply(200, user);
    axiosMock.onPost("/api/currentUser/last-online").reply(200, {});
    window.history.pushState({}, "", path);

    render(
      <QueryClientProvider
        client={
          new QueryClient({ defaultOptions: { queries: { retry: false } } })
        }
      >
        <App />
      </QueryClientProvider>,
    );
  };

  test.each(routes)("an instructor can open %s", async (path, page) => {
    renderAppAs(apiCurrentUserFixtures.instructorUser, path);

    expect(await screen.findByText(page)).toBeInTheDocument();
  });

  test.each(routes)("an admin can open %s", async (path, page) => {
    renderAppAs(apiCurrentUserFixtures.adminUser, path);

    expect(await screen.findByText(page)).toBeInTheDocument();
  });

  test.each(["/admin/listgamev2", "/instructor/listgamev2"])(
    "a player can't open %s",
    async (path) => {
      renderAppAs(apiCurrentUserFixtures.userOnly, path);

      expect(await screen.findByText("not-found")).toBeInTheDocument();
      expect(screen.queryByText("list-games")).not.toBeInTheDocument();
    },
  );
});
