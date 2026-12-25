import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { QueryClient, QueryClientProvider } from "react-query";
import { MemoryRouter } from "react-router";
import { setupServer } from "msw/node";

import { Default } from "../../../stories/pages/PlayPage.stories";

const server = setupServer(...Default.parameters.msw);

beforeAll(() => server.listen({ onUnhandledRequest: "error" }));
afterAll(() => server.close());

test("the play story loads a farm and supports buying, selling, and chat", async () => {
  const user = userEvent.setup();
  render(
    <QueryClientProvider client={new QueryClient()}>
      <MemoryRouter>
        <Default />
      </MemoryRouter>
    </QueryClientProvider>,
  );

  const manageCows = await screen.findByTestId("ManageCows");
  expect(
    within(manageCows).getByTestId("ManageCows-numOfCows"),
  ).toHaveTextContent(/^10$/);
  expect(await screen.findByText("Herd #1")).toBeInTheDocument();
  expect(await screen.findByText(/\$110\.00/)).toBeInTheDocument();

  await user.click(screen.getByTestId("buy-cow-button"));
  await user.click(screen.getByTestId("buy-cows-modal-submit"));
  await waitFor(() =>
    expect(
      within(manageCows).getByTestId("ManageCows-numOfCows"),
    ).toHaveTextContent(/^11$/),
  );
  expect(await screen.findByText("Herd #3")).toBeInTheDocument();

  await user.click(screen.getByTestId("sell-cow-button"));
  await user.type(screen.getByTestId("sell-herds-modal-input-11"), "2");
  await user.click(screen.getByTestId("sell-herds-modal-submit"));
  await waitFor(() =>
    expect(
      within(manageCows).getByTestId("ManageCows-numOfCows"),
    ).toHaveTextContent(/^9$/),
  );

  const chatToggle = screen.queryByTestId("playpage-chat-toggle");
  if (chatToggle) await user.click(chatToggle);
  expect(await screen.findByText("Hello World")).toBeInTheDocument();
  await user.type(
    screen.getByTestId("ChatMessageCreate-Message"),
    "Hello farm",
  );
  await user.click(screen.getByTestId("ChatMessageCreate-Send"));
  expect(await screen.findByText("Hello farm")).toBeInTheDocument();
});
