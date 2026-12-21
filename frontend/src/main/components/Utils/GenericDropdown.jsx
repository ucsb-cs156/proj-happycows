import React from "react";
import { Form } from "react-bootstrap";

// A labeled dropdown, as in proj-courses. `values` are what setValue is
// called with; `labels` can give some of them a friendlier name to show.
export default function GenericDropdown({
  value,
  values,
  labels = {},
  setValue,
  controlId,
  label,
}) {
  return (
    <Form.Group controlId={controlId}>
      <Form.Label>{label}</Form.Label>
      <Form.Select
        value={value}
        onChange={(event) => setValue(event.target.value)}
      >
        {values.map((v, i) => (
          <option key={v} data-testid={`${controlId}-option-${i}`} value={v}>
            {labels[v] ?? v}
          </option>
        ))}
      </Form.Select>
    </Form.Group>
  );
}
