import React, { useState } from "react";
import { Button, Form, Modal } from "react-bootstrap";
import { useChangeOwner, useOwners } from "main/utils/owners";

// A game and its course always have the same owner (#479), and so do a
// consent briefing and its game (#504).
const SAME_OWNER = {
  course:
    "Every game in this course, and their consent briefings, will get the same owner.",
  game: "If this game is in a course, it must have the same owner as the course. The consent briefings of this game will get the same owner.",
  briefing: "Once this briefing is in a game, it has the owner of the game.",
};

/**
 * The name of the user who owns a course or game, with a button to change it.
 * Use it only on pages for admins.
 *
 * - kind: "course", "game" or "briefing"
 * - id: the id of the course, game or briefing
 * - name: what to call it in the window that changes the owner
 * - ownerOf: for a briefing in a game, the name of the game. Its owner is the
 *   owner of the game, so it has no button.
 */
export default function Owner({ kind, id, name, ownerOf }) {
  const { data: owners } = useOwners();
  const { mutate: changeOwner } = useChangeOwner(kind);
  const [showModal, setShowModal] = useState(false);
  const [choice, setChoice] = useState(); // "" until somebody is chosen

  if (!owners) {
    return null;
  }

  const testid = `Owner-${kind}-${id}`;
  const ownerId = owners[`${kind}s`][id];
  const owner = owners.people.find((person) => person.id === ownerId);
  const currentChoice = String(ownerId ?? "");

  // Somebody who is no longer an instructor can stay the owner, but cannot be
  // chosen for anything else.
  const choices = owners.people.filter(
    (person) => person.canOwn || person === owner,
  );

  const openModal = () => {
    setChoice(currentChoice);
    setShowModal(true);
  };

  const closeModal = () => setShowModal(false);

  const save = (event) => {
    event.preventDefault();
    changeOwner({ id, ownerId: choice });
    closeModal();
  };

  return (
    <>
      <span className="me-2" data-testid={testid} title={owner?.email}>
        {owner?.fullName ?? "None"}
        {owner?.canOwn === false && " (not an instructor)"}
        {ownerOf && `, the owner of game "${ownerOf}"`}
      </span>
      {!ownerOf && (
        <Button
          variant="outline-secondary"
          size="sm"
          onClick={openModal}
          aria-label={`Change the owner of ${name}`}
          data-testid={`${testid}-change`}
        >
          Change
        </Button>
      )}
      <Modal
        show={showModal}
        onHide={closeModal}
        data-testid={`${testid}-modal`}
      >
        <Form onSubmit={save}>
          <Modal.Header closeButton>
            <Modal.Title>Change Owner</Modal.Title>
          </Modal.Header>
          <Modal.Body>
            <Form.Group controlId={`${testid}-select`}>
              <Form.Label>Owner of {name}</Form.Label>
              <Form.Select
                value={choice}
                onChange={(event) => setChoice(event.target.value)}
              >
                {!owner && <option value="">Choose an owner</option>}
                {choices.map((person) => (
                  <option key={person.id} value={person.id}>
                    {person.fullName} ({person.email})
                  </option>
                ))}
              </Form.Select>
              <Form.Text>
                Only instructors and admins can be chosen. To make somebody an
                instructor, use the Users page. {SAME_OWNER[kind]}
              </Form.Text>
            </Form.Group>
          </Modal.Body>
          <Modal.Footer>
            <Button variant="secondary" onClick={closeModal}>
              Cancel
            </Button>
            <Button type="submit" disabled={choice === currentChoice}>
              Save
            </Button>
          </Modal.Footer>
        </Form>
      </Modal>
    </>
  );
}
