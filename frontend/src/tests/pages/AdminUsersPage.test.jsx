import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "react-query";
import { MemoryRouter } from "react-router";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";

import AdminUsersPage from "main/pages/AdminUsersPage";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";
import usersFixtures from "fixtures/usersFixtures";

// The server pages, sorts and searches the users (see issues #490 and #491).
describe("AdminUsersPage tests", () => {
  const axiosMock = new AxiosMockAdapter(axios);

  const threePages = {
    content: usersFixtures.threeUsers,
    totalPages: 3,
    totalElements: 45,
  };

  beforeEach(() => {
    localStorage.clear();
    axiosMock.reset();
    axiosMock.resetHistory();
    axiosMock
      .onGet("/api/systemInfo")
      .reply(200, systemInfoFixtures.showingNeither);
    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.adminUser);
  });

  const renderPage = () =>
    render(
      <QueryClientProvider
        client={
          new QueryClient({ defaultOptions: { queries: { retry: false } } })
        }
      >
        <MemoryRouter>
          <AdminUsersPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

  const replyToBoth = (reply) => {
    axiosMock.onGet("/api/admin/users").reply(reply);
    axiosMock.onGet("/api/admin/users/q").reply(reply);
  };

  const usersRequests = () =>
    axiosMock.history.get.filter((request) =>
      request.url.startsWith("/api/admin/users"),
    );

  const expectLastRequest = (url, params) =>
    waitFor(() => {
      const requests = usersRequests();
      const last = requests[requests.length - 1];
      expect(last.url).toBe(url);
      expect(last.params).toEqual(params);
    });

  const everyone = (page, overrides = {}) => ({
    page,
    pageSize: 20,
    sortField: "id",
    sortDirection: "ASC",
    ...overrides,
  });

  const goToPage = async (number) => {
    fireEvent.click(
      await screen.findByTestId(`AdminUsersPage-pagination-${number}`),
    );
    await expectLastRequest("/api/admin/users", everyone(number - 1));
  };

  test("shows an empty table until the users arrive", async () => {
    replyToBoth(() => [200, threePages]);

    renderPage();

    expect(
      screen.queryByTestId("UsersTable-cell-row-0-col-id"),
    ).not.toBeInTheDocument();
    expect(
      await screen.findByTestId("UsersTable-cell-row-0-col-email"),
    ).toHaveTextContent("phtcon@ucsb.edu");
  });

  test("asks for the first page of everyone, by id, 20 at a time, and shows it", async () => {
    replyToBoth(() => [200, threePages]);

    renderPage();

    expect(await screen.findByText("Users")).toBeInTheDocument();
    await expectLastRequest("/api/admin/users", everyone(0));
    expect(
      await screen.findByTestId("UsersTable-cell-row-2-col-email"),
    ).toHaveTextContent("craig.zzyzx@example.org");
    expect(screen.getByLabelText("Sort By")).toHaveValue("id");
    expect(screen.getByLabelText("Sort Direction")).toHaveValue("ASC");
    expect(screen.getByLabelText("Page Size")).toHaveValue("20");
    expect(screen.getByTestId("AdminUsersPage-pagination-3")).toBeVisible();
    expect(
      screen.queryByTestId("AdminUsersPage-pagination-4"),
    ).not.toBeInTheDocument();
  });

  test("searching asks for the users that match, from the first page", async () => {
    replyToBoth(() => [200, threePages]);
    renderPage();
    await goToPage(2);

    const search = screen.getByLabelText("Search");
    fireEvent.change(search, { target: { value: "  Conrad " } });
    await expectLastRequest("/api/admin/users/q", {
      searchString: "Conrad",
      ...everyone(0),
    });

    // Only spaces, or nothing, is everyone again.
    fireEvent.change(search, { target: { value: "   " } });
    await expectLastRequest("/api/admin/users", everyone(0));
  });

  test("the page links move through the results of a search", async () => {
    replyToBoth(() => [200, threePages]);
    renderPage();
    fireEvent.change(screen.getByLabelText("Search"), {
      target: { value: "conrad" },
    });
    await expectLastRequest("/api/admin/users/q", {
      searchString: "conrad",
      ...everyone(0),
    });

    fireEvent.click(screen.getByTestId("AdminUsersPage-pagination-3"));

    await expectLastRequest("/api/admin/users/q", {
      searchString: "conrad",
      ...everyone(2),
    });
    expect(
      screen.getByTestId("AdminUsersPage-pagination-3").closest("li"),
    ).toHaveClass("active");
  });

  test("changing the sort or the page size asks again from the first page, and is remembered", async () => {
    replyToBoth(() => [200, threePages]);
    renderPage();

    await goToPage(2);
    fireEvent.change(screen.getByLabelText("Sort By"), {
      target: { value: "lastOnline" },
    });
    await expectLastRequest(
      "/api/admin/users",
      everyone(0, { sortField: "lastOnline" }),
    );
    expect(localStorage.getItem("UsersSearch.SortField")).toBe("lastOnline");

    fireEvent.click(screen.getByTestId("AdminUsersPage-pagination-2"));
    await expectLastRequest(
      "/api/admin/users",
      everyone(1, { sortField: "lastOnline" }),
    );
    fireEvent.change(screen.getByLabelText("Sort Direction"), {
      target: { value: "DESC" },
    });
    await expectLastRequest(
      "/api/admin/users",
      everyone(0, { sortField: "lastOnline", sortDirection: "DESC" }),
    );
    expect(localStorage.getItem("UsersSearch.SortDirection")).toBe("DESC");

    fireEvent.click(screen.getByTestId("AdminUsersPage-pagination-2"));
    await expectLastRequest(
      "/api/admin/users",
      everyone(1, { sortField: "lastOnline", sortDirection: "DESC" }),
    );
    fireEvent.change(screen.getByLabelText("Page Size"), {
      target: { value: "100" },
    });
    await expectLastRequest(
      "/api/admin/users",
      everyone(0, {
        pageSize: 100,
        sortField: "lastOnline",
        sortDirection: "DESC",
      }),
    );
    expect(localStorage.getItem("users-page-size")).toBe("100");
  });

  test("uses the choices remembered from an earlier visit", async () => {
    localStorage.setItem("UsersSearch.SortField", "email");
    localStorage.setItem("UsersSearch.SortDirection", "DESC");
    localStorage.setItem("users-page-size", "50");
    replyToBoth(() => [200, threePages]);

    renderPage();

    await expectLastRequest(
      "/api/admin/users",
      everyone(0, { pageSize: 50, sortField: "email", sortDirection: "DESC" }),
    );
    expect(screen.getByLabelText("Sort By")).toHaveValue("email");
    expect(screen.getByLabelText("Sort Direction")).toHaveValue("DESC");
    expect(screen.getByLabelText("Page Size")).toHaveValue("50");
  });

  // Otherwise the server would refuse every request.
  test("replaces remembered choices that are no longer allowed", async () => {
    localStorage.setItem("UsersSearch.SortField", "googleSub");
    localStorage.setItem("UsersSearch.SortDirection", "asc");
    localStorage.setItem("users-page-size", "37");
    replyToBoth(() => [200, threePages]);

    renderPage();

    await expectLastRequest("/api/admin/users", everyone(0));
    expect(localStorage.getItem("UsersSearch.SortField")).toBe("id");
    expect(localStorage.getItem("UsersSearch.SortDirection")).toBe("ASC");
    expect(localStorage.getItem("users-page-size")).toBe("20");
  });

  test("keeps showing the users while the next page loads", async () => {
    let sendSecondPage;
    replyToBoth((config) =>
      config.params.page === 0
        ? [200, threePages]
        : new Promise((resolve) => {
            sendSecondPage = () =>
              resolve([
                200,
                {
                  content: [{ ...usersFixtures.threeUsers[0], id: 21 }],
                  totalPages: 3,
                },
              ]);
          }),
    );
    renderPage();
    expect(
      await screen.findByTestId("UsersTable-cell-row-0-col-id"),
    ).toHaveTextContent("1");

    fireEvent.click(screen.getByTestId("AdminUsersPage-pagination-2"));
    await expectLastRequest("/api/admin/users", everyone(1));
    expect(
      screen.getByTestId("UsersTable-cell-row-0-col-id"),
    ).toHaveTextContent("1");

    sendSecondPage();
    await waitFor(() =>
      expect(
        screen.getByTestId("UsersTable-cell-row-0-col-id"),
      ).toHaveTextContent("21"),
    );
  });

  test("when nothing matches, the table is empty and the page links stay on page 1", async () => {
    replyToBoth(() => [200, { content: [], totalPages: 0 }]);
    renderPage();
    fireEvent.change(screen.getByLabelText("Search"), {
      target: { value: "nobody" },
    });
    await expectLastRequest("/api/admin/users/q", {
      searchString: "nobody",
      ...everyone(0),
    });

    fireEvent.click(screen.getByTestId("AdminUsersPage-pagination-next"));
    fireEvent.click(screen.getByTestId("AdminUsersPage-pagination-prev"));

    await expectLastRequest("/api/admin/users/q", {
      searchString: "nobody",
      ...everyone(0),
    });
    expect(
      screen.queryByTestId("UsersTable-cell-row-0-col-id"),
    ).not.toBeInTheDocument();
  });

  test("after Suspend, the same page of the same search is shown again, with the change", async () => {
    let suspended = false;
    replyToBoth(() => [
      200,
      {
        content: [{ ...usersFixtures.threeUsers[0], suspended }],
        totalPages: 3,
      },
    ]);
    axiosMock.onPost("/api/admin/users/suspend").reply((config) => {
      suspended = true;
      return [
        200,
        { message: `User with id ${config.params.userId} suspended` },
      ];
    });
    renderPage();
    fireEvent.change(screen.getByLabelText("Search"), {
      target: { value: "conrad" },
    });
    fireEvent.click(await screen.findByTestId("AdminUsersPage-pagination-2"));
    await expectLastRequest("/api/admin/users/q", {
      searchString: "conrad",
      ...everyone(1),
    });
    const requestsBefore = usersRequests().length;

    fireEvent.click(
      await screen.findByTestId("UsersTable-cell-row-0-col-Suspend-button"),
    );
    fireEvent.click(await screen.findByText("Confirm Suspend"));

    await waitFor(() =>
      expect(
        screen.getByTestId("UsersTable-cell-row-0-col-suspended"),
      ).toHaveTextContent("true"),
    );
    expect(axiosMock.history.post[0].params).toEqual({ userId: 1 });
    expect(usersRequests().length).toBeGreaterThan(requestsBefore);
    await expectLastRequest("/api/admin/users/q", {
      searchString: "conrad",
      ...everyone(1),
    });
    expect(screen.getByLabelText("Search")).toHaveValue("conrad");
  });
});
