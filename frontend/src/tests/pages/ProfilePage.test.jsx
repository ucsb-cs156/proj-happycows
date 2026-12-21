import { render, screen } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "react-query";
import { MemoryRouter } from "react-router";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";

import ProfilePage from "main/pages/ProfilePage";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";
import { consentFixtures } from "fixtures/consentFixtures";

describe("ProfilePage tests", () => {
  const queryClient = new QueryClient();
  const axiosMock = new AxiosMockAdapter(axios);

  beforeEach(() => {
    axiosMock.reset();
    axiosMock.resetHistory();
    axiosMock
      .onGet("/api/systemInfo")
      .reply(200, systemInfoFixtures.showingNeither);
    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.userOnly);
    axiosMock.onGet("/api/consent-decisions/mine").reply(200, []);
  });

  test("shows the player's research consent decisions", async () => {
    axiosMock
      .onGet("/api/consent-decisions/mine")
      .reply(200, consentFixtures.decisions);

    render(
      <QueryClientProvider client={new QueryClient()}>
        <MemoryRouter>
          <ProfilePage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(
      await screen.findByRole("heading", { name: "Research consent" }),
    ).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Chem Cows" })).toBeInTheDocument();
  });

  test("renders correctly for regular logged in user", async () => {
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <ProfilePage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(await screen.findByText("Phillip Conrad")).toBeInTheDocument();
    expect(screen.getAllByText("pconrad.cis@gmail.com")[1]).toBeInTheDocument();
  });

  test("renders correctly for admin user from UCSB", async () => {
    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.adminUser);

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <ProfilePage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(await screen.findByText("Phillip Conrad")).toBeInTheDocument();
    expect(screen.getAllByText("phtcon@ucsb.edu")[1]).toBeInTheDocument();
    expect(screen.getByTestId("role-badge-user")).toBeInTheDocument();
    expect(screen.getByTestId("role-badge-member")).toBeInTheDocument();
    expect(screen.getByTestId("role-badge-admin")).toBeInTheDocument();
    expect(screen.getByTestId("role-missing-instructor")).toBeInTheDocument();
  });

  test("shows an instructor badge for an instructor who is not an admin", async () => {
    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.instructorUser);

    render(
      <QueryClientProvider client={new QueryClient()}>
        <MemoryRouter>
          <ProfilePage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(
      await screen.findByTestId("role-badge-instructor"),
    ).toHaveTextContent("instructor");
    expect(screen.getByTestId("role-missing-admin")).toBeInTheDocument();
  });
});
