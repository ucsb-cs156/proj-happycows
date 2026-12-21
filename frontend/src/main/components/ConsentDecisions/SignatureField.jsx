import { Form } from "react-bootstrap";

const NAME_REQUIRED = "Type your full name to sign.";

// The full name that a player types to sign a consent decision. The backend
// accepts at most 255 characters, and not a blank name.
// - register and errors: from the form's useForm()
export default function SignatureField({ register, errors }) {
  return (
    <Form.Group className="mb-3" controlId="consent-fullName">
      <Form.Label>Your full name, as your signature</Form.Label>
      <Form.Control
        autoComplete="name"
        isInvalid={Boolean(errors.fullName)}
        {...register("fullName", {
          validate: (value) => value.trim() !== "" || NAME_REQUIRED,
          maxLength: {
            value: 255,
            message: "Your full name can have at most 255 characters.",
          },
        })}
      />
      <Form.Control.Feedback type="invalid">
        {errors.fullName?.message}
      </Form.Control.Feedback>
    </Form.Group>
  );
}
