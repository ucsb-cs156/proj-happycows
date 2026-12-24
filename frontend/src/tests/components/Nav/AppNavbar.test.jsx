import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "react-query";
import { MemoryRouter } from "react-router";
import AppNavbar from "main/components/Nav/AppNavbar";
import { currentUserFixtures } from "fixtures/currentUserFixtures";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";
import { vi } from "vitest";

describe("AppNavbar tests", () => {
  const queryClient = new QueryClient();

  test("renders correctly for regular logged in user", async () => {
    const currentUser = currentUserFixtures.userOnly;
    const doLogin = vi.fn();

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AppNavbar currentUser={currentUser} doLogin={doLogin} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(
      await screen.findByText("Welcome, pconrad.cis@gmail.com"),
    ).toBeInTheDocument();
    expect(
      screen.queryByTestId("appnavbar-instructor-dropdown"),
    ).not.toBeInTheDocument();
  });

  test("is left out when a page is printed", () => {
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AppNavbar currentUser={currentUserFixtures.userOnly} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(screen.getByTestId("AppNavbar")).toHaveClass("d-print-none");
  });

  // The items of an open menu, with their addresses
  const itemsOf = (menu) =>
    [...menu.querySelectorAll(".dropdown-item")].map((item) => [
      item.textContent,
      item.getAttribute("href"),
    ]);

  // See issue #500: the Instructor menu opens the instructor view
  const INSTRUCTOR_ITEMS = [
    ["Create Game", "/instructor/creategame"],
    ["List Games", "/instructor/listgamev2"],
    ["Courses", "/instructor/listcourses"],
    ["Consent Briefings", "/instructor/consent-briefings"],
    // See issue #498
    ["Banned Words", "/instructor/bannedwords"],
    ["Manage Jobs", "/instructor/jobs"],
    ["Instructor Reports", "/instructor/reports"],
  ];

  test("an instructor has only the Instructor menu, with the pages for their own things", async () => {
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AppNavbar currentUser={currentUserFixtures.instructorUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const menu = await screen.findByTestId("appnavbar-instructor-dropdown");
    expect(
      screen.queryByTestId("appnavbar-admin-dropdown"),
    ).not.toBeInTheDocument();
    fireEvent.click(screen.getByText("Instructor"));
    await screen.findByText("Courses");
    expect(itemsOf(menu)).toEqual(INSTRUCTOR_ITEMS);
  });

  test("an admin has both menus, each with its own id", async () => {
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AppNavbar currentUser={currentUserFixtures.adminUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const adminMenu = await screen.findByTestId("appnavbar-admin-dropdown");
    const instructorMenu = screen.getByTestId("appnavbar-instructor-dropdown");
    expect(screen.getByRole("button", { name: "Admin" }).id).toBe(
      "appnavbar-admin-dropdown",
    );
    expect(screen.getByRole("button", { name: "Instructor" }).id).toBe(
      "appnavbar-instructor-dropdown",
    );

    // the Instructor menu has no Users or Developer Info
    fireEvent.click(screen.getByText("Instructor"));
    await waitFor(() =>
      expect(itemsOf(instructorMenu)).toEqual(INSTRUCTOR_ITEMS),
    );
    fireEvent.click(screen.getByText("Admin"));
    await waitFor(() =>
      expect(itemsOf(adminMenu)).toEqual([
        ["Create Game", "/admin/creategame"],
        ["List Games", "/admin/listgamev2"],
        ["Courses", "/admin/listcourses"],
        ["Consent Briefings", "/admin/consent-briefings"],
        ["Users", "/admin/users"],
        ["Banned Words", "/admin/bannedwords"],
        ["Manage Jobs", "/admin/jobs"],
        ["Instructor Reports", "/admin/reports"],
        ["Developer Info", "/developer"],
      ]),
    );
  });

  test("renders correctly for admin user", async () => {
    const currentUser = currentUserFixtures.adminUser;
    const doLogin = vi.fn();

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AppNavbar currentUser={currentUser} doLogin={doLogin} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(
      await screen.findByText("Welcome, phtcon@ucsb.edu"),
    ).toBeInTheDocument();
    const adminMenu = screen.getByTestId("appnavbar-admin-dropdown");
    expect(adminMenu).toBeInTheDocument();
    fireEvent.click(screen.getByText("Admin"));
    expect(await screen.findByText("List Games")).toBeInTheDocument();
    expect(screen.getByText("Consent Briefings")).toHaveAttribute(
      "href",
      "/admin/consent-briefings",
    );
    expect(screen.getByText("Banned Words")).toHaveAttribute(
      "href",
      "/admin/bannedwords",
    );
    expect(screen.queryByText("List Games V2")).not.toBeInTheDocument();
  });

  test("instructors can access consent briefings from the navigation", async () => {
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AppNavbar currentUser={currentUserFixtures.instructorUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const instructorMenu = screen.getByTestId("appnavbar-instructor-dropdown");
    expect(instructorMenu).toBeInTheDocument();
    fireEvent.click(screen.getByText("Instructor"));
    const consentBriefingsLink = await screen.findByText("Consent Briefings");
    expect(consentBriefingsLink).toHaveAttribute(
      "href",
      "/instructor/consent-briefings",
    );
  });

  test("renders H2Console and Swagger links correctly", async () => {
    const currentUser = currentUserFixtures.adminUser;
    const systemInfo = systemInfoFixtures.showingAll;

    const doLogin = vi.fn();

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AppNavbar
            currentUser={currentUser}
            systemInfo={systemInfo}
            doLogin={doLogin}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(await screen.findByText("H2Console")).toBeInTheDocument();
    const swaggerMenu = screen.getByText("Swagger");
    expect(swaggerMenu).toBeInTheDocument();
  });

  test("renders the AppNavbarLocalhost when on http://localhost:3000", async () => {
    const currentUser = currentUserFixtures.userOnly;
    const systemInfo = systemInfoFixtures.showingAll;
    const doLogin = vi.fn();

    delete window.location;
    window.location = new URL("http://localhost:3000");

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AppNavbar
            currentUser={currentUser}
            systemInfo={systemInfo}
            doLogin={doLogin}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(await screen.findByTestId("AppNavbarLocalhost")).toBeInTheDocument();
  });

  test("renders the AppNavbarLocalhost when on http://127.0.0.1:3000", async () => {
    const currentUser = currentUserFixtures.userOnly;
    const systemInfo = systemInfoFixtures.showingAll;
    const doLogin = vi.fn();

    delete window.location;
    window.location = new URL("http://127.0.0.1:3000");

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AppNavbar
            currentUser={currentUser}
            systemInfo={systemInfo}
            doLogin={doLogin}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(await screen.findByTestId("AppNavbarLocalhost")).toBeInTheDocument();
  });

  test("does NOT render the AppNavbarLocalhost when on localhost:8080", async () => {
    const currentUser = currentUserFixtures.userOnly;
    const systemInfo = systemInfoFixtures.showingAll;
    const doLogin = vi.fn();

    delete window.location;
    window.location = new URL("http://localhost:8080");

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AppNavbar
            currentUser={currentUser}
            systemInfo={systemInfo}
            doLogin={doLogin}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(await screen.findByTestId("AppNavbar")).toBeInTheDocument();
    expect(screen.queryByTestId(/AppNavbarLocalhost/i)).toBeNull();
  });

  test("when oauthlogin undefined, default value is used", async () => {
    const currentUser = currentUserFixtures.notLoggedIn;
    const systemInfo = systemInfoFixtures.oauthLoginUndefined;
    const doLogin = vi.fn();

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AppNavbar
            currentUser={currentUser}
            systemInfo={systemInfo}
            doLogin={doLogin}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    await screen.findByText("Log In");
    expect(screen.getByText("Log In")).toHaveAttribute(
      "href",
      "/oauth2/authorization/google",
    );
  });
});
