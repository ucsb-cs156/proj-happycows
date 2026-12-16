import { fireEvent, render, screen } from "@testing-library/react";
import ManageCows from "main/components/Game/ManageCows";
import farmerFixtures from "fixtures/farmerFixtures";
import { vi } from "vitest";

describe("ManageCows tests", () => {
  const farmer = farmerFixtures.oneFarmer[0];
  const game = { cowPrice: 100, purchaseFee: 1, sellingFee: 2, milkPrice: 1 };
  const onBuyClick = vi.fn();
  const onSellClick = vi.fn();

  beforeEach(() => {
    vi.clearAllMocks();
  });

  test("renders without crashing when the game has not loaded", () => {
    render(<ManageCows farmer={farmer} />);

    expect(screen.getByTestId("ManageCows")).toBeInTheDocument();
    expect(screen.getByText("Purchase Fee: $0 per cow")).toBeInTheDocument();
    expect(screen.getByText("Selling Fee: $0 per cow")).toBeInTheDocument();
  });

  test("shows the purchase and selling fees charged per cow", () => {
    render(<ManageCows farmer={farmer} game={game} />);

    expect(screen.getByText("Purchase Fee: $1 per cow")).toBeInTheDocument();
    expect(screen.getByText("Selling Fee: $2 per cow")).toBeInTheDocument();
    expect(
      screen.getByText(
        /costs the current cow price plus the purchase fee per cow/i,
      ),
    ).toBeInTheDocument();
  });

  test("shows a message instead of the buttons when it is read only", () => {
    render(<ManageCows farmer={farmer} game={game} readOnly={true} />);

    expect(screen.getByTestId("ManageCows-ViewOnly")).toHaveTextContent(
      "This page is for viewing only, cannot buy and sell cows.",
    );
    expect(screen.queryByTestId("buy-cow-button")).not.toBeInTheDocument();
    expect(screen.queryByTestId("sell-cow-button")).not.toBeInTheDocument();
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
});
