import { fireEvent, render, screen } from "@testing-library/react";
import DownloadBriefing from "main/components/ConsentBriefings/DownloadBriefing";

describe("DownloadBriefing", () => {
  const links = () =>
    screen
      .queryAllByRole("link")
      .map((item) => [item.textContent, item.getAttribute("href")]);

  test("offers a file in each format, once it is open", () => {
    render(<DownloadBriefing url="/api/briefing" />);
    const button = screen.getByRole("button", { name: "Download" });
    expect(links()).toEqual([]);

    fireEvent.click(button);

    expect(links()).toEqual([
      ["Word (.docx)", "/api/briefing?format=DOCX"],
      ["PDF (.pdf)", "/api/briefing?format=PDF"],
      ["Markdown (.md)", "/api/briefing?format=MARKDOWN"],
    ]);
  });

  test("keeps the parameters of the address, and is not printed", () => {
    render(<DownloadBriefing url="/api/briefing?gameId=2" />);
    const button = screen.getByRole("button", { name: "Download" });
    fireEvent.click(button);

    expect(links()[1]).toEqual([
      "PDF (.pdf)",
      "/api/briefing?gameId=2&format=PDF",
    ]);
    expect(button).toHaveClass("btn-outline-primary");
    expect(button).toHaveAttribute("id", "download-briefing");
    expect(button.closest(".d-print-none")).toBeInTheDocument();
    expect(button.closest(".btn-group")).toBeInTheDocument();
  });
});
