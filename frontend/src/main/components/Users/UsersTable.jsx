import React, { useState } from "react";
import OurTable, { ButtonColumn } from "main/components/OurTable";
import PageSizeSelector from "main/components/Utils/PageSizeSelector";
import { formatTime } from "main/utils/dateUtils";
import {
  useMakeInstructor,
  useRemoveInstructor,
  useRestoreUser,
  useSuspendUser,
} from "main/utils/users";
import usePageSize from "main/utils/usePageSize";
import { Button, Modal } from "react-bootstrap";

const PAGE_SIZE_OPTIONS = [20, 50, 100, 200, 500];
const DEFAULT_PAGE_SIZE = 20;
const PAGE_SIZE_STORAGE_KEY = "users-page-size";

export default function UsersTable({ users }) {
  const { mutate: suspendUser } = useSuspendUser();
  const { mutate: restoreUser } = useRestoreUser();
  const { mutate: makeInstructor } = useMakeInstructor();
  const { mutate: removeInstructor } = useRemoveInstructor();
  const [showSuspendModal, setShowSuspendModal] = useState(false);
  const [showRestoreModal, setShowRestoreModal] = useState(false);
  const [showInstructorModal, setShowInstructorModal] = useState(false);
  const [selectedCell, setSelectedCell] = useState(null);

  const [pageSize, handlePageSizeChange] = usePageSize({
    storageKey: PAGE_SIZE_STORAGE_KEY,
    options: PAGE_SIZE_OPTIONS,
    defaultPageSize: DEFAULT_PAGE_SIZE,
  });

  const suspendCallback = async (cell) => {
    setSelectedCell(cell);
    setShowSuspendModal(true);
  };

  const restoreCallback = async (cell) => {
    setSelectedCell(cell);
    setShowRestoreModal(true);
  };

  const instructorCallback = (cell) => {
    setSelectedCell(cell);
    setShowInstructorModal(true);
  };

  const confirmSuspend = async () => {
    suspendUser(selectedCell);
    setShowSuspendModal(false);
  };

  const confirmRestore = async () => {
    restoreUser(selectedCell);
    setShowRestoreModal(false);
  };

  // The window makes the selected user an instructor, or removes the role if
  // they already have it.
  const removing = selectedCell?.row.original.instructor;

  const confirmInstructor = () => {
    const changeRole = removing ? removeInstructor : makeInstructor;
    changeRole(selectedCell);
    setShowInstructorModal(false);
  };

  const columns = [
    {
      Header: "id",
      accessor: "id", // accessor is the "key" in the data
    },
    {
      Header: "First Name",
      accessor: "givenName",
    },
    {
      Header: "Last Name",
      accessor: "familyName",
    },
    {
      Header: "Email",
      accessor: "email",
    },
    {
      Header: "Last Online",
      accessor: "lastOnline",
      Cell: ({ value }) => formatTime(value),
    },
    {
      Header: "Admin",
      id: "admin",
      accessor: (row, _rowIndex) => String(row.admin), // hack needed for boolean values to show up
    },
    {
      Header: "Instructor",
      id: "instructor",
      accessor: (row, _rowIndex) => String(row.instructor), // hack needed for boolean values to show up
    },
    {
      Header: "Suspended",
      id: "suspended",
      accessor: (row, _rowIndex) => String(row.suspended), // hack needed for boolean values to show up
    },
    ButtonColumn("Suspend", "danger", suspendCallback, "UsersTable"),
    ButtonColumn("Restore", "primary", restoreCallback, "UsersTable"),
    {
      Header: "Instructor Role",
      id: "instructorRole",
      Cell: ({ cell }) => (
        <Button
          variant={cell.row.original.instructor ? "danger" : "primary"}
          onClick={() => instructorCallback(cell)}
          data-testid={`UsersTable-cell-row-${cell.row.index}-col-instructorRole-button`}
        >
          {cell.row.original.instructor
            ? "Remove Instructor"
            : "Make Instructor"}
        </Button>
      ),
    },
  ];

  const suspendModal = (
    <Modal show={showSuspendModal} onHide={() => setShowSuspendModal(false)}>
      <Modal.Header closeButton>
        <Modal.Title>Suspend User</Modal.Title>
      </Modal.Header>
      <Modal.Body>
        Are you sure you want to suspend {selectedCell?.row.values.email}?
      </Modal.Body>
      <Modal.Footer>
        <Button variant="secondary" onClick={() => setShowSuspendModal(false)}>
          Cancel
        </Button>
        <Button variant="danger" onClick={confirmSuspend}>
          Confirm Suspend
        </Button>
      </Modal.Footer>
    </Modal>
  );

  const restoreModal = (
    <Modal show={showRestoreModal} onHide={() => setShowRestoreModal(false)}>
      <Modal.Header closeButton>
        <Modal.Title>Restore User</Modal.Title>
      </Modal.Header>
      <Modal.Body>
        Are you sure you want to restore {selectedCell?.row.values.email}?
      </Modal.Body>
      <Modal.Footer>
        <Button variant="secondary" onClick={() => setShowRestoreModal(false)}>
          Cancel
        </Button>
        <Button variant="primary" onClick={confirmRestore}>
          Confirm Restore
        </Button>
      </Modal.Footer>
    </Modal>
  );

  const instructorModal = (
    <Modal
      show={showInstructorModal}
      onHide={() => setShowInstructorModal(false)}
    >
      <Modal.Header closeButton>
        <Modal.Title>
          {removing ? "Remove Instructor" : "Make Instructor"}
        </Modal.Title>
      </Modal.Header>
      <Modal.Body>
        {removing
          ? `Are you sure you want to remove the instructor role from ${selectedCell.row.values.email}?`
          : `Are you sure you want to make ${selectedCell?.row.values.email} an instructor?`}
      </Modal.Body>
      <Modal.Footer>
        <Button
          variant="secondary"
          onClick={() => setShowInstructorModal(false)}
        >
          Cancel
        </Button>
        <Button
          variant={removing ? "danger" : "primary"}
          onClick={confirmInstructor}
        >
          {removing ? "Confirm Remove Instructor" : "Confirm Make Instructor"}
        </Button>
      </Modal.Footer>
    </Modal>
  );

  return (
    <>
      <PageSizeSelector
        value={pageSize}
        onChange={handlePageSizeChange}
        options={PAGE_SIZE_OPTIONS}
        testid={"UsersTable-page-size-selector"}
      />
      <OurTable
        data={users}
        columns={columns}
        testid={"UsersTable"}
        pageSize={pageSize}
      />
      {suspendModal}
      {restoreModal}
      {instructorModal}
    </>
  );
}
