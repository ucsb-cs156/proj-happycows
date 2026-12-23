import { ButtonGroup, Dropdown, DropdownButton } from "react-bootstrap";

const FORMATS = [
  { format: "DOCX", label: "Word (.docx)" },
  { format: "PDF", label: "PDF (.pdf)" },
  { format: "MARKDOWN", label: "Markdown (.md)" },
];

// Downloads a consent briefing as a file (see issue #511). The backend makes the
// file, and gives it a name.
// - url: the endpoint, with any parameters except the format
function DownloadBriefing({ url }) {
  const separator = url.includes("?") ? "&" : "?";

  return (
    <DropdownButton
      as={ButtonGroup}
      className="d-print-none"
      id="download-briefing"
      title="Download"
      variant="outline-primary"
    >
      {FORMATS.map(({ format, label }) => (
        <Dropdown.Item key={format} href={`${url}${separator}format=${format}`}>
          {label}
        </Dropdown.Item>
      ))}
    </DropdownButton>
  );
}

export default DownloadBriefing;
