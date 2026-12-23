import { fireEvent, render, screen } from "@testing-library/react";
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

  test("an instructor has an Instructor menu with their Courses", async () => {
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AppNavbar currentUser={currentUserFixtures.instructorUser} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(
      await screen.findByTestId("appnavbar-instructor-dropdown"),
    ).toBeInTheDocument();
    expect(
      screen.queryByTestId("appnavbar-admin-dropdown"),
    ).not.toBeInTheDocument();
    fireEvent.click(screen.getByText("Instructor"));
    expect(screen.getByText("Create Game")).toHaveAttribute(
      "href",
      "/admin/creategame",
    );
    expect(screen.getByText("List Games")).toHaveAttribute(
      "href",
      "/admin/listgamev2",
    );
    expect(await screen.findByText("Courses")).toHaveAttribute(
      "href",
      "/admin/listcourses",
    );
    expect(screen.getByText("Manage Jobs")).toHaveAttribute(
      "href",
      "/admin/jobs",
    );
    expect(screen.getByText("Instructor Reports")).toHaveAttribute(
      "href",
      "/admin/reports",
    );
    // See issue #498
    expect(screen.getByText("Banned Words")).toHaveAttribute(
      "href",
      "/admin/bannedwords",
    );
  });

  test("an admin who is also an instructor has only the Admin menu", async () => {
    const admin = currentUserFixtures.adminUser;
    const adminAndInstructor = {
      ...admin,
      root: {
        ...admin.root,
        rolesList: [...admin.root.rolesList, "ROLE_INSTRUCTOR"],
      },
    };

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AppNavbar currentUser={adminAndInstructor} />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(
      await screen.findByTestId("appnavbar-admin-dropdown"),
    ).toBeInTheDocument();
    expect(
      screen.queryByTestId("appnavbar-instructor-dropdown"),
    ).not.toBeInTheDocument();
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
      "/admin/consent-briefings",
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
