import { fireEvent, render, screen, within } from "@testing-library/react";
import ManageCows from "main/components/Game/ManageCows";
import farmerFixtures from "fixtures/farmerFixtures";
import { setScreenWidth } from "tests/testutils/mockScreen";
import { vi } from "vitest";

describe("ManageCows tests", () => {
  const farmer = farmerFixtures.oneFarmer[0];
  const game = { cowPrice: 100, purchaseFee: 1, sellingFee: 2, milkPrice: 3 };
  const onBuyClick = vi.fn();
  const onSellClick = vi.fn();

  beforeEach(() => {
    vi.clearAllMocks();
  });

  // The label and value of each line of the list, in order
  const facts = () => {
    const list = screen.getByTestId("ManageCows-facts");
    const labels = within(list)
      .getAllByRole("term")
      .map((term) => term.textContent);
    const values = within(list)
      .getAllByRole("definition")
      .map((definition) => definition.textContent);
    return labels.map((label, i) => [label, values[i]]);
  };

  test("renders without crashing when the game has not loaded", () => {
    render(<ManageCows farmer={farmer} />);

    expect(screen.getByTestId("ManageCows")).toBeInTheDocument();
    expect(screen.getByTestId("ManageCows-purchaseFee")).toHaveTextContent(
      "$0 per cow",
    );
    expect(screen.getByTestId("ManageCows-sellingFee")).toHaveTextContent(
      "$0 per cow",
    );
  });

  test("lists the number of cows, the prices and the fees, each with its own label (#459)", () => {
    render(<ManageCows farmer={farmer} game={game} />);

    expect(facts()).toEqual([
      ["🐮 Number of Cows", "5"],
      ["💵 Market Cow Price", "$100"],
      ["Purchase Fee", "$1 per cow"],
      ["Selling Fee", "$2 per cow"],
      ["🥛 Current Milk Price", "$3"],
    ]);
    expect(screen.getByTestId("ManageCows-numOfCows")).toHaveTextContent("5");
    expect(screen.getByTestId("ManageCows-cowPrice")).toHaveTextContent("$100");
    expect(screen.getByTestId("ManageCows-milkPrice")).toHaveTextContent("$3");
  });

  test("puts each label on the left and its value, in bold, on the right", () => {
    render(<ManageCows farmer={farmer} game={game} />);

    const list = screen.getByTestId("ManageCows-facts");
    expect(list).toHaveClass("mb-2");
    within(list)
      .getAllByRole("term")
      .forEach((term) => {
        expect(term).toHaveClass("fw-normal");
        expect(term.parentElement).toHaveClass(
          "d-flex",
          "justify-content-between",
          "gap-2",
          "mb-1",
        );
        expect(term.parentElement.parentElement).toBe(list);
      });
    within(list)
      .getAllByRole("definition")
      .forEach((definition) =>
        expect(definition).toHaveClass(
          "mb-0",
          "text-end",
          "fw-bold",
          "text-nowrap",
        ),
      );
  });

  test("shows a message instead of the buttons and the note when it is read only", () => {
    render(<ManageCows farmer={farmer} game={game} readOnly={true} />);

    expect(screen.getByTestId("ManageCows-ViewOnly")).toHaveTextContent(
      "This page is for viewing only, cannot buy and sell cows.",
    );
    expect(screen.queryByTestId("buy-cow-button")).not.toBeInTheDocument();
    expect(screen.queryByTestId("sell-cow-button")).not.toBeInTheDocument();
    expect(screen.queryByTestId("ManageCows-note")).not.toBeInTheDocument();
  });

  test("the buy button calls only onBuyClick", () => {
    render(
      <ManageCows
        farmer={farmer}
        game={game}
        onBuyClick={onBuyClick}
        onSellClick={onSellClick}
      />,
    );

    expect(screen.queryByTestId("ManageCows-ViewOnly")).not.toBeInTheDocument();
    fireEvent.click(screen.getByTestId("buy-cow-button"));
    expect(onBuyClick).toHaveBeenCalledTimes(1);
    expect(onSellClick).not.toHaveBeenCalled();
  });

  test("the sell button calls only onSellClick", () => {
    render(
      <ManageCows
        farmer={farmer}
        game={game}
        onBuyClick={onBuyClick}
        onSellClick={onSellClick}
      />,
    );

    fireEvent.click(screen.getByTestId("sell-cow-button"));
    expect(onSellClick).toHaveBeenCalledTimes(1);
    expect(onBuyClick).not.toHaveBeenCalled();
  });

  test("the buttons are side by side, each filling its half", () => {
    render(<ManageCows farmer={farmer} game={game} />);

    const row = screen.getByTestId("ManageCows-buttons");
    expect(row).toHaveClass("row", "g-2", "mb-3");
    ["buy-cow-button", "sell-cow-button"].forEach((testid) => {
      const button = screen.getByTestId(testid);
      expect(button).toHaveClass("w-100");
      expect(button.parentElement).toHaveClass("col");
      expect(button.parentElement.parentElement).toBe(row);
    });
  });

  describe("the note on how prices are worked out", () => {
    const note = () => screen.getByTestId("ManageCows-note");
    const toggle = () => screen.queryByTestId("ManageCows-note-toggle");

    test("is always shown on a wide screen, with no button to close it", () => {
      setScreenWidth(768);
      render(<ManageCows farmer={farmer} game={game} />);

      expect(note()).toBeVisible();
      expect(note()).toHaveTextContent(
        "Buying cows costs the current cow price plus the purchase fee per cow.",
      );
      expect(note()).toHaveTextContent(
        "Selling revenue is the current cow price multiplied by the health of the cow's herd (as a percentage), minus the selling fee per cow.",
      );
      expect(toggle()).not.toBeInTheDocument();
      expect(screen.getByText("How prices are worked out")).toHaveClass(
        "mb-1",
        "fw-bold",
      );
    });

    test("is closed at first on a narrow screen, and the player can open and close it", () => {
      setScreenWidth(767);
      render(<ManageCows farmer={farmer} game={game} />);

      expect(note()).not.toBeVisible();
      expect(note()).toHaveAttribute("id", "ManageCows-note");
      expect(toggle()).toHaveTextContent(/^▸ How prices are worked out$/);
      expect(toggle()).toHaveAttribute("aria-expanded", "false");
      expect(toggle()).toHaveAttribute("aria-controls", "ManageCows-note");
      expect(toggle()).toHaveClass("btn-link", "p-0", "mb-1", "text-start");

      fireEvent.click(toggle());
      expect(note()).toBeVisible();
      expect(toggle()).toHaveTextContent(/^▾ How prices are worked out$/);
      expect(toggle()).toHaveAttribute("aria-expanded", "true");

      fireEvent.click(toggle());
      expect(note()).not.toBeVisible();
      expect(toggle()).toHaveAttribute("aria-expanded", "false");
    });

    test("is shown when a closed note's screen becomes wide, as when a phone is turned sideways", () => {
      setScreenWidth(390);
      render(<ManageCows farmer={farmer} game={game} />);
      expect(note()).not.toBeVisible();

      setScreenWidth(844);
      expect(note()).toBeVisible();
      expect(toggle()).not.toBeInTheDocument();

      setScreenWidth(390);
      expect(note()).not.toBeVisible();
    });
  });
});
