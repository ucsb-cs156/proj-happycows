import { render, screen, waitFor } from "@testing-library/react";
import FarmStats from "main/components/Game/FarmStats";
import farmerFixtures from "fixtures/farmerFixtures";

describe("FarmStats tests", () => {
  test("renders without crashing", () => {
    render(<FarmStats farmer={farmerFixtures.oneFarmer[0]} />);
  });

  test("contains correct content", async () => {
    render(<FarmStats farmer={farmerFixtures.oneFarmer[0]} />);

    await waitFor(() => {
      expect(screen.getByText(/Total Wealth: \$1000/)).toBeInTheDocument();
    });

    expect(screen.getByText(/Cow Health: 98%/)).toBeInTheDocument();
    expect(screen.getByText(/Total Cows Bought: 5/)).toBeInTheDocument();
    expect(screen.getByText(/Total Cows Sold: 5/)).toBeInTheDocument();
    expect(screen.getByText(/💀 Cow Deaths: 5/)).toBeInTheDocument();
  });

  test("shows the cow for the farm's health next to Cow Health (#457)", () => {
    render(<FarmStats farmer={farmerFixtures.oneFarmer[0]} />);
    const cow = screen.getByTestId("FarmStats-cowFace");
    expect(cow).toHaveAttribute("alt", "Smiling cow");
    expect(cow).toHaveAttribute("width", "48");
    expect(cow.parentElement).toHaveTextContent("❤️ Cow Health: 98%");
  });

  test("shows a frowning cow when the farm's health is low", () => {
    render(
      <FarmStats
        farmer={{ ...farmerFixtures.oneFarmer[0], cowHealth: 31.5 }}
      />,
    );
    expect(screen.getByTestId("FarmStats-cowFace")).toHaveAttribute(
      "alt",
      "Frowning cow",
    );
    expect(screen.getByText("❤️ Cow Health: 31.5%")).toBeInTheDocument();
  });
});
