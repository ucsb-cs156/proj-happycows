import React from "react";
import { render, fireEvent, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import BuyCowsModal from "main/components/Game/BuyCowsModal";
import farmerFixtures from "fixtures/farmerFixtures";
import { vi } from "vitest";
import "@testing-library/jest-dom";

const mockToast = vi.fn();
const mockToastError = vi.fn();
const BUY_NEG_WARN = "Warning: You cannot buy a negative number of cows!";
const BUY_FRAC_WARN =
  "Warning: You cannot buy a fractional number of cows! Please enter a whole number.";
vi.mock("react-toastify", async () => {
  const originalModule = await vi.importActual("react-toastify");
  return {
    __esModule: true,
    ...originalModule,
    toast: {
      ...originalModule.toast,
      warn: (message) => mockToast(message),
      error: (message) => mockToastError(message),
    },
  };
});

describe("BuyCowsModal", () => {
  const mockOnClose = vi.fn();
  const mockSetNumber = vi.fn();
  const mockOnBuy = vi.fn();
  window.alert = vi.fn();

  beforeEach(() => {
    vi.clearAllMocks();
  });

  test("toast warning not present when buying 0 cows", async () => {
    render(
      <BuyCowsModal
        isOpen={true}
        onClose={mockOnClose}
        setNumber={mockSetNumber}
      />,
    );

    const input = screen.getByTestId("buy-cows-modal-input");
    fireEvent.change(input, { target: { value: "0" } });

    expect(BUY_NEG_WARN.length).toBeGreaterThan(0);
    expect(BUY_FRAC_WARN.length).toBeGreaterThan(0);
    expect(mockSetNumber).toHaveBeenCalledWith("0");
    expect(mockToast).not.toHaveBeenCalledWith(BUY_NEG_WARN);
    expect(mockToast).not.toHaveBeenCalledWith(BUY_FRAC_WARN);
  });

  test("toast warning for inputing fractional number when buying cows", async () => {
    render(
      <BuyCowsModal
        isOpen={true}
        onClose={mockOnClose}
        setNumber={mockSetNumber}
      />,
    );

    const input = screen.getByTestId("buy-cows-modal-input");
    fireEvent.change(input, { target: { value: "1.5" } });

    expect(mockSetNumber).toHaveBeenCalledWith("1.5");
    expect(mockToast).toHaveBeenCalledWith(
      "Warning: You cannot buy a fractional number of cows! Please enter a whole number.",
    );
  });

  test("window alert warning for buying fractional number of cows", async () => {
    render(
      <BuyCowsModal
        isOpen={true}
        onClose={mockOnClose}
        farmer={farmerFixtures.oneFarmer[0]}
        number={1.5}
        onBuy={mockOnBuy}
        setNumber={mockSetNumber}
      />,
    );

    fireEvent.click(screen.getByTestId("buy-cows-modal-submit"));

    expect(window.alert).toHaveBeenCalledWith(
      "You cannot buy a fractional number of cows! Please enter a whole number.",
    );
    expect(mockOnBuy).not.toHaveBeenCalled();
  });

  test("renders the modal when isOpen is true", () => {
    render(
      <BuyCowsModal
        isOpen={true}
        onClose={mockOnClose}
        setNumber={mockSetNumber}
      />,
    );

    expect(screen.getByTestId("buy-cows-modal")).toBeInTheDocument();
  });

  test("the submit button is labeled Buy", () => {
    render(
      <BuyCowsModal
        isOpen={true}
        onClose={mockOnClose}
        setNumber={mockSetNumber}
      />,
    );

    expect(screen.getByText("Buy")).toBeInTheDocument();
  });

  test("does not render the modal when isOpen is false", () => {
    render(
      <BuyCowsModal
        isOpen={false}
        onClose={mockOnClose}
        setNumber={mockSetNumber}
      />,
    );

    expect(screen.queryByTestId("buy-cows-modal")).not.toBeInTheDocument();
  });

  test("is removed as soon as it is closed, so Buy cannot be clicked again while it fades out", () => {
    const { rerender } = render(
      <BuyCowsModal
        isOpen={true}
        onClose={mockOnClose}
        setNumber={mockSetNumber}
      />,
    );
    expect(screen.getByTestId("buy-cows-modal-submit")).toBeInTheDocument();

    rerender(
      <BuyCowsModal
        isOpen={false}
        onClose={mockOnClose}
        setNumber={mockSetNumber}
      />,
    );

    expect(screen.queryByTestId("buy-cows-modal")).not.toBeInTheDocument();
    expect(
      screen.queryByTestId("buy-cows-modal-submit"),
    ).not.toBeInTheDocument();
  });

  test("does not trigger fractional toast warning when input is cleared to empty string", async () => {
    const localSetNumber = vi.fn();
    render(
      <BuyCowsModal
        isOpen={true}
        onClose={mockOnClose}
        number="1.5"
        setNumber={localSetNumber}
      />,
    );

    const input = screen.getByTestId("buy-cows-modal-input");
    fireEvent.change(input, { target: { value: "" } });

    expect(localSetNumber).toHaveBeenCalledWith("");
    // Ensures clearing to empty string doesn't erroneously throw a fractional warning
    expect(mockToast).not.toHaveBeenCalledWith(BUY_FRAC_WARN);
  });

  test("calls onClose and setNumber when close button is clicked", () => {
    render(
      <BuyCowsModal
        isOpen={true}
        onClose={mockOnClose}
        setNumber={mockSetNumber}
      />,
    );

    fireEvent.click(screen.getByRole("button", { name: "Close" }));
    expect(mockOnClose).toHaveBeenCalled();
    expect(mockSetNumber).toHaveBeenCalledWith(1);
  });

  test("calls onClose and setNumber when cancel button is clicked", () => {
    render(
      <BuyCowsModal
        isOpen={true}
        onClose={mockOnClose}
        setNumber={mockSetNumber}
      />,
    );

    fireEvent.click(screen.getByTestId("buy-cows-modal-cancel"));
    expect(mockOnClose).toHaveBeenCalled();
    expect(mockSetNumber).toHaveBeenCalledWith(1);
  });

  test("calls onBuy with correct arguments when buy button is clicked", async () => {
    const number = 5;
    render(
      <BuyCowsModal
        isOpen={true}
        onClose={mockOnClose}
        farmer={farmerFixtures.oneFarmer[0]}
        number={number}
        onBuy={mockOnBuy}
        setNumber={mockSetNumber}
      />,
    );

    fireEvent.click(screen.getByTestId("buy-cows-modal-submit"));

    await waitFor(() =>
      expect(mockOnBuy).toHaveBeenCalledWith(
        farmerFixtures.oneFarmer[0],
        number,
      ),
    );
  });

  test("buying 0 cows closes the modal and shows an error toast without calling onBuy", async () => {
    render(
      <BuyCowsModal
        isOpen={true}
        onClose={mockOnClose}
        farmer={farmerFixtures.oneFarmer[0]}
        number={0}
        onBuy={mockOnBuy}
        setNumber={mockSetNumber}
      />,
    );

    fireEvent.click(screen.getByTestId("buy-cows-modal-submit"));

    expect(mockToastError).toHaveBeenCalledWith("You must buy at least 1 cow.");
    expect(window.alert).not.toHaveBeenCalled();
    expect(mockOnBuy).not.toHaveBeenCalled();
    expect(mockSetNumber).toHaveBeenCalledWith(1);
    expect(mockOnClose).toHaveBeenCalled();
  });

  test("shows total cost including purchase fee", () => {
    render(
      <BuyCowsModal
        isOpen={true}
        onClose={mockOnClose}
        number={3}
        game={{ cowPrice: 100, purchaseFee: 5 }}
        setNumber={mockSetNumber}
      />,
    );

    expect(screen.getByTestId("buy-cows-modal-total-cost")).toHaveTextContent(
      "Total cost: $315.00",
    );
  });

  test("total cost treats a missing purchase fee as 0", () => {
    render(
      <BuyCowsModal
        isOpen={true}
        onClose={mockOnClose}
        number={2}
        game={{ cowPrice: 10 }}
        setNumber={mockSetNumber}
      />,
    );

    expect(screen.getByTestId("buy-cows-modal-total-cost")).toHaveTextContent(
      "Total cost: $20.00",
    );
  });

  test("total cost is $0.00 when the input is empty", () => {
    render(
      <BuyCowsModal
        isOpen={true}
        onClose={mockOnClose}
        number=""
        game={{ cowPrice: 10, purchaseFee: 1 }}
        setNumber={mockSetNumber}
      />,
    );

    expect(screen.getByTestId("buy-cows-modal-total-cost")).toHaveTextContent(
      "Total cost: $0.00",
    );
  });

  test("total cost is not shown when game is not loaded", () => {
    render(
      <BuyCowsModal
        isOpen={true}
        onClose={mockOnClose}
        number={2}
        setNumber={mockSetNumber}
      />,
    );

    expect(
      screen.queryByTestId("buy-cows-modal-total-cost"),
    ).not.toBeInTheDocument();
  });

  test("windows toolkit warning for buying negative cows", async () => {
    const number2 = -3;

    render(
      <BuyCowsModal
        isOpen={true}
        onClose={mockOnClose}
        farmer={farmerFixtures.oneFarmer[0]}
        number={number2}
        onBuy={mockOnBuy}
        setNumber={mockSetNumber}
      />,
    );

    fireEvent.click(screen.getByTestId("buy-cows-modal-submit"));

    expect(window.alert).toHaveBeenCalledWith(
      "You cannot buy a negative number of cows! Please enter a non-negative number.",
    );
  });

  test("toast warning for inputing negative number when buying cows", async () => {
    render(
      <BuyCowsModal
        isOpen={true}
        onClose={mockOnClose}
        setNumber={mockSetNumber}
      />,
    );

    const input = screen.getByTestId("buy-cows-modal-input");

    fireEvent.change(input, { target: { value: "-3" } });
    expect(mockSetNumber).toHaveBeenCalledWith("-3");
    expect(mockToast).toHaveBeenCalledTimes(1);
    const msg = "Warning: You cannot buy a negative number of cows!";
    expect(msg.length).toBeGreaterThan(0);
    expect(mockToast).toHaveBeenCalledWith(msg);
  });

  test("no negative warning toast when buying 0 cows", async () => {
    render(
      <BuyCowsModal
        isOpen={true}
        onClose={mockOnClose}
        setNumber={mockSetNumber}
      />,
    );

    const input = screen.getByTestId("buy-cows-modal-input");

    fireEvent.change(input, { target: { value: "0" } });
    expect(mockSetNumber).toHaveBeenCalledWith("0");
    expect(mockToast).not.toHaveBeenCalledWith(
      "Warning: You cannot buy a negative number of cows!",
    );
  });

  test("toast warning not present when input is empty", async () => {
    const localSetNumber = vi.fn();
    render(
      <BuyCowsModal
        isOpen={true}
        onClose={mockOnClose}
        number="5"
        setNumber={localSetNumber}
      />,
    );

    const input = screen.getByTestId("buy-cows-modal-input");
    fireEvent.change(input, { target: { value: "" } });

    expect(localSetNumber).toHaveBeenCalledWith("");
    expect(mockToast).not.toHaveBeenCalledWith(BUY_FRAC_WARN);
    expect(mockToast).not.toHaveBeenCalled();
  });

  test("updates the number state on input change", () => {
    render(
      <BuyCowsModal
        isOpen={true}
        onClose={mockOnClose}
        setNumber={mockSetNumber}
      />,
    );

    const input = screen.getByTestId("buy-cows-modal-input");

    fireEvent.change(input, { target: { value: "10" } });
    expect(mockSetNumber).toHaveBeenCalledWith("10");
  });

  test("Check styling of modal components for footer", () => {
    render(
      <BuyCowsModal
        isOpen={true}
        onClose={mockOnClose}
        setNumber={mockSetNumber}
      />,
    );

    const footer = screen.getByTestId("buy-cows-modal-footer");
    expect(footer).toBeInTheDocument();
    expect(footer).toHaveStyle("border-top-width: 0px");
  });

  test("Check styling of modal components", () => {
    render(
      <BuyCowsModal
        isOpen={true}
        onClose={mockOnClose}
        setNumber={mockSetNumber}
      />,
    );

    expect(screen.getByTestId("buy-cows-modal-footer")).toHaveAttribute(
      "style",
      expect.stringContaining("border-top"),
    );
  });

  test("is easy to use on a phone (#460)", () => {
    render(
      <BuyCowsModal
        isOpen={true}
        onClose={mockOnClose}
        setNumber={mockSetNumber}
        number={123456}
      />,
    );

    // CowsModals.css gives the close button and the number box their sizes
    expect(screen.getByTestId("buy-cows-modal").closest(".modal")).toHaveClass(
      "cows-modal",
    );
    // the same title and close button as the window to sell cows
    expect(screen.getByText("Buy cows")).toHaveClass("modal-title");
    expect(screen.getByRole("button", { name: "Close" })).toHaveClass(
      "btn-close",
    );
    // the label belongs to the number box, which asks for the number keypad
    const input = screen.getByLabelText(
      "Please specify the number of cows you'd like to buy below.",
    );
    expect(input).toBe(screen.getByTestId("buy-cows-modal-input"));
    expect(input).toHaveAttribute("inputmode", "numeric");
    expect(input).toHaveClass("cow-count-input");
    expect(input).toHaveValue(123456);
  });

  // Regression tests ported from the f26-15 team's fix
  // (https://github.com/ucsb-cs156-f26/proj-happycows-f26-15/pull/22):
  // the Buy button and the Enter key go through one form submit handler, and
  // anything that is not a string of digits is rejected without calling onBuy.
  describe("buy quantity validation", () => {
    const fractionalAlert =
      "You cannot buy a fractional number of cows! Please enter a whole number.";
    const wholeNumberAlert =
      "You must buy a whole number of cows! Please enter digits only.";

    const renderModal = (number) =>
      render(
        <BuyCowsModal
          isOpen={true}
          onClose={mockOnClose}
          farmer={farmerFixtures.oneFarmer[0]}
          number={number}
          onBuy={mockOnBuy}
          setNumber={mockSetNumber}
        />,
      );

    const submitWith = async (submission) => {
      const user = userEvent.setup();
      if (submission === "click") {
        await user.click(screen.getByTestId("buy-cows-modal-submit"));
      } else {
        await user.click(screen.getByTestId("buy-cows-modal-input"));
        await user.keyboard("{Enter}");
      }
    };

    test.each([
      ["1.2", "click", fractionalAlert],
      ["1.2", "Enter", fractionalAlert],
      [1.5, "click", fractionalAlert],
      ["1e2", "click", wholeNumberAlert],
      ["1e2", "Enter", wholeNumberAlert],
      ["0x10", "click", wholeNumberAlert],
      ["+3", "click", wholeNumberAlert],
      ["1.0", "click", wholeNumberAlert],
      ["", "click", wholeNumberAlert],
      ["", "Enter", wholeNumberAlert],
    ])(
      "rejects quantity '%s' submitted via %s without calling onBuy",
      async (number, submission, expectedAlert) => {
        renderModal(number);

        await submitWith(submission);

        expect(window.alert).toHaveBeenCalledExactlyOnceWith(expectedAlert);
        expect(mockOnBuy).not.toHaveBeenCalled();
        expect(mockOnClose).not.toHaveBeenCalled();
        expect(mockSetNumber).not.toHaveBeenCalled();
        expect(mockToastError).not.toHaveBeenCalled();
      },
    );

    test.each(["click", "Enter"])(
      "submits a whole-number quantity via %s",
      async (submission) => {
        renderModal("5");

        await submitWith(submission);

        expect(mockOnBuy).toHaveBeenCalledExactlyOnceWith(
          farmerFixtures.oneFarmer[0],
          "5",
        );
        expect(window.alert).not.toHaveBeenCalled();
        expect(mockSetNumber).toHaveBeenCalledWith(1);
        expect(mockOnClose).toHaveBeenCalledOnce();
      },
    );

    test("warns on change for scientific notation but still stores the value", () => {
      render(
        <BuyCowsModal
          isOpen={true}
          onClose={mockOnClose}
          setNumber={mockSetNumber}
        />,
      );

      fireEvent.change(screen.getByTestId("buy-cows-modal-input"), {
        target: { value: "1e2" },
      });

      expect(mockSetNumber).toHaveBeenCalledWith("1e2");
      expect(mockToast).toHaveBeenCalledExactlyOnceWith(
        "Warning: You must buy a whole number of cows! Please enter digits only.",
      );
    });

    test("does not warn on change for a whole number", () => {
      render(
        <BuyCowsModal
          isOpen={true}
          onClose={mockOnClose}
          setNumber={mockSetNumber}
        />,
      );

      fireEvent.change(screen.getByTestId("buy-cows-modal-input"), {
        target: { value: "12" },
      });

      expect(mockSetNumber).toHaveBeenCalledWith("12");
      expect(mockToast).not.toHaveBeenCalled();
    });
  });

  test("the cancel button does not submit the form", () => {
    render(
      <BuyCowsModal
        isOpen={true}
        onClose={mockOnClose}
        farmer={farmerFixtures.oneFarmer[0]}
        number={5}
        onBuy={mockOnBuy}
        setNumber={mockSetNumber}
      />,
    );

    fireEvent.click(screen.getByTestId("buy-cows-modal-cancel"));

    expect(mockOnBuy).not.toHaveBeenCalled();
    expect(mockOnClose).toHaveBeenCalled();
  });
});
