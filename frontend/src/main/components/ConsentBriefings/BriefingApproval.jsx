import { useState } from "react";
import { Alert, Button, Form, Modal } from "react-bootstrap";
import { useForm } from "react-hook-form";
import {
  describeStatus,
  useApproveBriefing,
  useWithdrawApproval,
} from "main/utils/consentBriefings";

const WITHDRAW =
  "Players will be told that this is only a test, until somebody approves the briefing again. Continue?";

// Why nobody can approve this briefing now, or undefined if an admin can
const whyNot = ({ locked, content }) => {
  if (locked) {
    return "This briefing is in a game as a test, so it can't be approved. Its players were told that their data won't be used for research. If no player has decided about it yet, take it off the game first: List Games has a Consent Briefings button for each game. Otherwise, duplicate it, approve the copy, and choose the copy for the game. Players will then be asked again.";
  }
  if (!content?.complete) {
    return "This briefing isn't complete yet, so it can't be approved. It needs a title, and each section needs a text, or has to be marked as not applicable.";
  }
};

/**
 * Whether a briefing is approved, and for admins, buttons to approve it, to
 * correct its reference and to take the approval away (see issue #512).
 */
export default function BriefingApproval({ briefing, isAdmin }) {
  const { id, betaTestMode, locked, protocolReference } = briefing;
  const [showModal, setShowModal] = useState(false);
  const approve = useApproveBriefing(id);
  const withdraw = useWithdrawApproval(id);
  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm();
  const reasonNotTo = betaTestMode ? whyNot(briefing) : undefined;

  const openModal = () => {
    reset({ protocolReference });
    setShowModal(true);
  };
  const closeModal = () => setShowModal(false);

  return (
    <Alert
      variant={betaTestMode ? "warning" : "success"}
      className="d-print-none"
      data-testid="BriefingApproval"
    >
      <p>
        <strong>{describeStatus(briefing)}.</strong>{" "}
        {betaTestMode
          ? "Players are told that this is only a test, and their data can't be used for research."
          : "Players see the reference above the title. If anybody changes the text, the briefing needs a new approval."}
      </p>
      {reasonNotTo && <p className="mb-0">{reasonNotTo}</p>}
      {!isAdmin && !reasonNotTo && betaTestMode && (
        <p className="mb-0">
          Download it, and submit it to the Human Subjects Committee. Once the
          committee has approved it, an admin can approve it here.
        </p>
      )}
      {isAdmin && !reasonNotTo && (
        <Button size="sm" className="me-2" onClick={openModal}>
          {betaTestMode ? "Approve" : "Correct the reference"}
        </Button>
      )}
      {isAdmin && !betaTestMode && !locked && (
        <Button
          size="sm"
          variant="outline-danger"
          disabled={withdraw.isLoading}
          onClick={() => window.confirm(WITHDRAW) && withdraw.mutate()}
        >
          Take the approval away
        </Button>
      )}
      <Modal
        show={showModal}
        onHide={closeModal}
        data-testid="BriefingApproval-modal"
      >
        <Form
          onSubmit={handleSubmit((data) =>
            approve.mutate(data, { onSuccess: closeModal }),
          )}
          noValidate
        >
          <Modal.Header closeButton>
            <Modal.Title>
              {betaTestMode ? "Approve this briefing" : "Correct the reference"}
            </Modal.Title>
          </Modal.Header>
          <Modal.Body>
            {betaTestMode && (
              <p>
                Do this only after the Human Subjects Committee has approved
                exactly this text, or decided that it is exempt. Players will no
                longer be told that it is only a test, and the data of those who
                say yes can be used for research.
              </p>
            )}
            <Form.Group controlId="BriefingApproval-reference">
              <Form.Label>Protocol number or exemption reference</Form.Label>
              <Form.Control
                isInvalid={Boolean(errors.protocolReference)}
                {...register("protocolReference", {
                  validate: (value) =>
                    Boolean(value?.trim()) ||
                    "Enter the protocol number or exemption reference.",
                  maxLength: {
                    value: 255,
                    message: "The reference can have at most 255 characters.",
                  },
                })}
              />
              <Form.Control.Feedback type="invalid">
                {errors.protocolReference?.message}
              </Form.Control.Feedback>
              <Form.Text>Players see this above the title.</Form.Text>
            </Form.Group>
          </Modal.Body>
          <Modal.Footer>
            <Button variant="secondary" onClick={closeModal}>
              Cancel
            </Button>
            <Button type="submit" disabled={approve.isLoading}>
              {betaTestMode ? "Approve" : "Save"}
            </Button>
          </Modal.Footer>
        </Form>
      </Modal>
    </Alert>
  );
}
