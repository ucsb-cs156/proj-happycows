import {
  Button,
  Form,
  Row,
  Col,
  OverlayTrigger,
  Tooltip,
} from "react-bootstrap";
import { useForm } from "react-hook-form";
import { useBackend } from "main/utils/useBackend";
import { findNewestOfGame } from "main/utils/consentBriefings";
import { useEffect, useState } from "react";
import HealthUpdateStrategiesDropdown from "main/components/Game/HealthStrategiesUpdateDropdown";
import CourseSelectDropdown from "main/components/Courses/CourseSelectDropdown";
import { useCurrentUser } from "main/utils/currentUser";
import {
  useAdminView,
  useOwnOnlyParams,
  useViewPath,
} from "main/utils/instructorView";
import { useOwners } from "main/utils/owners";

// The fields that get their starting values from /api/game/defaults
const FIELDS_WITH_SERVER_DEFAULTS = [
  "startingBalance",
  "cowPrice",
  "purchaseFee",
  "sellingFee",
  "milkPrice",
  "degradationRate",
  "carryingCapacity",
  "capacityPerUser",
];

// What happens to the players when the briefing changes. Without a selected
// briefing, the game stops asking.
const describeBriefingChange = (previousBriefingId, selectedBriefing) => {
  if (!selectedBriefing) {
    return "Players will no longer be asked for a decision. If a player has already decided about the current briefing, it stays with this game, and you can choose it again later.";
  }
  const { gameId, betaTestMode } = selectedBriefing;
  const sentences = [];
  if (gameId != null) {
    sentences.push(
      "Players will be asked about this briefing again, except those who have already decided about it.",
    );
  } else {
    sentences.push(
      previousBriefingId == null
        ? "Players will be asked about this briefing."
        : "Players will be asked about this briefing instead of the current one, even if they have already answered.",
      "It cannot be edited while it is in this game, and once a player has decided about it, it stays with this game.",
    );
  }
  if (betaTestMode) {
    sentences.push(
      "It is in beta test mode: players are told that it is only a test, and their answers cannot be used for research.",
    );
  }
  return sentences.join(" ");
};

// A duplicate has the same title as the original, so the title is not enough
const describeBriefing = ({ id, content, betaTestMode }) =>
  `${id}: ${content?.title || "No title"} (${betaTestMode ? "beta testing" : "approved"})`;

// - chooseOwner: for a new game, an admin can choose its owner (#499). The
//   Create Game page of the Admin menu sets it.
function GameForm({
  initialGame,
  submitAction,
  buttonLabel = "Create",
  chooseOwner = false,
}) {
  let modifiedGame = initialGame ? { ...initialGame } : {}; // make a shallow copy of initialGame

  if (modifiedGame.startingDate) {
    modifiedGame.startingDate = modifiedGame.startingDate.split("T")[0];
  }

  if (modifiedGame.lastDate) {
    modifiedGame.lastDate = modifiedGame.lastDate.split("T")[0];
  }

  // Stryker disable all
  const {
    register,
    formState: { errors },
    handleSubmit,
    resetField,
    getFieldState,
    getValues,
    setValue,
    watch,
  } = useForm(
    // modifiedGame is guaranteed to be defined (initialGame or {})
    { defaultValues: modifiedGame },
  );
  // Stryker restore all

  // Stryker disable all
  const { data: healthUpdateStrategies } = useBackend(
    "/api/game/all-health-update-strategies",
    {
      method: "GET",
      url: "/api/game/all-health-update-strategies",
    },
  );
  // Stryker restore all

  // Stryker disable all
  const { data: defaultValuesData } = useBackend("/api/game/defaults", {
    method: "GET",
    url: "/api/game/defaults",
  });
  // Stryker restore all

  // In the instructor view, only your own courses and briefings, for an admin
  // too (#500)
  const ownOnlyParams = useOwnOnlyParams();
  const viewPath = useViewPath();
  const { data: consentBriefings } = useBackend(
    ["/api/consent-briefings", ownOnlyParams],
    {
      method: "GET",
      url: "/api/consent-briefings",
      params: ownOnlyParams,
    },
  );
  const allBriefings = consentBriefings ?? [];
  // A briefing must have the same owner as its game (#504). An instructor gets
  // only their own briefings, but an admin gets all of them, except in the
  // instructor view. A new game belongs to whoever creates it, unless an admin
  // chooses another owner (#499). A game in a course has the owner of the
  // course (#479).
  const { data: currentUser } = useCurrentUser();
  const isAdmin = useAdminView();
  const canChooseOwner = Boolean(chooseOwner && isAdmin && !initialGame);
  const { data: owners } = useOwners({
    enabled: Boolean(isAdmin && (initialGame || canChooseOwner)),
  });
  const [chosenOwnerId, setChosenOwnerId] = useState(null);
  const courseId = watch("courseId");
  const inCourse = canChooseOwner && courseId != null;
  const gameOwnerId = initialGame
    ? owners?.games[initialGame.id]
    : inCourse
      ? owners?.courses[courseId]
      : (chosenOwnerId ?? currentUser.root?.user?.id);
  // A briefing can be in only one game. This game can ask again about the one
  // that was attached to it last, but not about the ones before it.
  const newestBriefing = findNewestOfGame(allBriefings, initialGame?.id);
  const briefingOptions = allBriefings.filter(
    (briefing) =>
      briefing === newestBriefing ||
      (briefing.gameId == null &&
        (!isAdmin || briefing.ownerId === gameOwnerId)),
  );
  const hasStoppedAsking =
    newestBriefing && initialGame.consentBriefingId == null;

  // When the owner changes, a briefing of the one before can't stay chosen
  const chosenBriefingId = watch("consentBriefingId");
  const [briefingCleared, setBriefingCleared] = useState(false);
  useEffect(() => {
    const chosen = consentBriefings?.find(
      (briefing) => String(briefing.id) === String(chosenBriefingId),
    );
    if (canChooseOwner && chosen && chosen.ownerId !== gameOwnerId) {
      setValue("consentBriefingId", "");
      setBriefingCleared(true);
    }
  }, [
    canChooseOwner,
    consentBriefings,
    chosenBriefingId,
    gameOwnerId,
    setValue,
  ]);

  // The defaults can arrive after the admin has started typing, so only fill in
  // the fields that the admin has not changed. (reset with keepDirtyValues is not
  // a substitute: it drops untouched fields, such as the dates, from the
  // submitted values.)
  useEffect(() => {
    if (defaultValuesData && !initialGame) {
      FIELDS_WITH_SERVER_DEFAULTS.forEach((field) => {
        if (!getFieldState(field).isDirty) {
          resetField(field, { defaultValue: defaultValuesData[field] });
        }
      });
    }
  }, [defaultValuesData, initialGame, getFieldState, resetField]);

  useEffect(() => {
    if (
      initialGame &&
      consentBriefings &&
      !getFieldState("consentBriefingId").isDirty
    ) {
      resetField("consentBriefingId", {
        defaultValue: initialGame.consentBriefingId ?? "",
      });
    }
  }, [consentBriefings, getFieldState, initialGame, resetField]);

  const testid = "GameForm";
  const curr = new Date();
  const today = curr.toLocaleDateString("en-CA"); // Canadian english gives YYYY-MM-DD
  // Default end date is 4 months after the default start date (today); see issue #250
  const fourMonthsLater = new Date(
    curr.getFullYear(),
    curr.getMonth() + 4,
    curr.getDate(),
  ).toLocaleDateString("en-CA");
  const DefaultVals = {
    name: "",
    startingBalance: defaultValuesData?.startingBalance || "10000",
    cowPrice: defaultValuesData?.cowPrice || "100",
    purchaseFee: defaultValuesData?.purchaseFee ?? 0,
    sellingFee: defaultValuesData?.sellingFee ?? 0,
    milkPrice: defaultValuesData?.milkPrice || "1",
    degradationRate: defaultValuesData?.degradationRate || 0.001,
    carryingCapacity: defaultValuesData?.carryingCapacity || 100,
    startingDate: today,
    lastDate: fourMonthsLater,
  };

  const belowStrategy = defaultValuesData?.belowCapacityStrategy;
  const aboveStrategy = defaultValuesData?.aboveCapacityStrategy;

  const submitWithConsentWarning = (data) => {
    const previousBriefingId = initialGame?.consentBriefingId ?? null;
    const selectedBriefingId =
      data.consentBriefingId === "" || data.consentBriefingId == null
        ? null
        : Number(data.consentBriefingId);

    if (selectedBriefingId !== previousBriefingId) {
      const selectedBriefing = briefingOptions.find(
        (briefing) => briefing.id === selectedBriefingId,
      );
      const message = describeBriefingChange(
        previousBriefingId,
        selectedBriefing,
      );
      if (!window.confirm(`${message} Continue?`)) {
        return;
      }
    }

    submitAction({
      ...data,
      consentBriefingId: selectedBriefingId,
      ...(canChooseOwner && { ownerId: gameOwnerId ?? null }),
    });
  };

  return (
    <Form onSubmit={handleSubmit(submitWithConsentWarning)}>
      {initialGame && (
        <Form.Group className="mb-3">
          <Form.Label htmlFor="id">Id</Form.Label>
          <Form.Control
            data-testid={`${testid}-id`}
            id="id"
            type="text"
            {...register("id")}
            value={initialGame.id}
            disabled
          />
        </Form.Group>
      )}

      <div className="border-bottom mb-3"></div>

      <Row
        className="flex justify-content-start"
        style={{ width: "80%" }}
        data-testid={`${testid}-r0`}
      >
        <Col className="" md={6}>
          <Form.Group className="mb-3">
            <Form.Label htmlFor="name">Game Name</Form.Label>
            <OverlayTrigger
              placement="top"
              overlay={
                <Tooltip>
                  This is the name farmers will see when joining the game.
                </Tooltip>
              }
              delay="5"
            >
              <Form.Control
                data-testid={`${testid}-name`}
                id="name"
                type="text"
                defaultValue={DefaultVals.name}
                isInvalid={!!errors.name}
                {...register("name", { required: "Game name is required" })}
              />
            </OverlayTrigger>
            <Form.Control.Feedback type="invalid">
              {errors.name?.message}
            </Form.Control.Feedback>
          </Form.Group>
        </Col>
        <Col md={2}>
          <Form.Group className="mb-3">
            <Form.Label htmlFor="hidden">Hidden</Form.Label>
            <Form.Check
              type="switch"
              id="hidden"
              data-testid={`${testid}-hidden`}
              defaultChecked={DefaultVals.hidden}
              {...register("hidden")}
            />
          </Form.Group>
        </Col>
        <Col md={4}>
          <Form.Group className="mb-3">
            <Form.Label htmlFor="startingBalance">Starting Balance</Form.Label>
            <OverlayTrigger
              placement="top"
              overlay={
                <Tooltip>
                  Each farmer starts with this amount of money in dollars.
                </Tooltip>
              }
              delay="100"
            >
              <Form.Control
                id="startingBalance"
                data-testid={`${testid}-startingBalance`}
                type="number"
                step="0.01"
                defaultValue={DefaultVals.startingBalance}
                isInvalid={!!errors.startingBalance}
                {...register("startingBalance", {
                  valueAsNumber: true,
                  required: "Starting Balance is required",
                  min: {
                    value: 0.0,
                    message: "Starting Balance must be ≥ 0.00",
                  },
                })}
              />
            </OverlayTrigger>
            <Form.Control.Feedback type="invalid">
              {errors.startingBalance?.message}
            </Form.Control.Feedback>
          </Form.Group>
        </Col>
      </Row>

      <Row
        className="flex justify-content-start"
        style={{ width: "80%" }}
        data-testid={`${testid}-r1`}
      >
        <Col md={6}>
          <Form.Group className="mb-3">
            <Form.Label htmlFor="cowPrice">Cow Price</Form.Label>
            <OverlayTrigger
              placement="top"
              overlay={
                <Tooltip>
                  This is the price to purchase cows. The selling price is this
                  amount times the health of the cows on that farm.
                </Tooltip>
              }
              delay="100"
            >
              <Form.Control
                data-testid={`${testid}-cowPrice`}
                id="cowPrice"
                type="number"
                step="0.01"
                defaultValue={DefaultVals.cowPrice}
                isInvalid={!!errors.cowPrice}
                {...register("cowPrice", {
                  valueAsNumber: true,
                  required: "Cow price is required",
                  min: { value: 0.01, message: "Cow price must be ≥ 0.01" },
                })}
              />
            </OverlayTrigger>

            <Form.Control.Feedback type="invalid">
              {errors.cowPrice?.message}
            </Form.Control.Feedback>
          </Form.Group>
        </Col>
        <Col md={6}>
          <Form.Group className="mb-3">
            <Form.Label htmlFor="milkPrice">Milk Price</Form.Label>
            <OverlayTrigger
              placement="top"
              overlay={
                <Tooltip>
                  This is the amount of money the farmer earns in profits for
                  each cow every time it is milked if it is at 100% health. When
                  a cow is at health less than 100%, the amount earned is
                  multiplied by that percentage (e.g. 75% of the milk price if
                  the health is at 75%).
                </Tooltip>
              }
              delay="100"
            >
              <Form.Control
                data-testid={`${testid}-milkPrice`}
                id="milkPrice"
                type="number"
                step="0.01"
                defaultValue={DefaultVals.milkPrice}
                isInvalid={!!errors.milkPrice}
                {...register("milkPrice", {
                  valueAsNumber: true,
                  required: "Milk price is required",
                  min: { value: 0.01, message: "Milk price must be ≥ 0.01" },
                })}
              />
            </OverlayTrigger>
            <Form.Control.Feedback type="invalid">
              {errors.milkPrice?.message}
            </Form.Control.Feedback>
          </Form.Group>
        </Col>
      </Row>

      <Row
        className="flex justify-content-start"
        style={{ width: "80%" }}
        data-testid={`${testid}-r-fees`}
      >
        <Col md={6}>
          <Form.Group className="mb-3">
            <Form.Label htmlFor="sellingFee">Selling Fee</Form.Label>
            <Form.Control
              data-testid={`${testid}-sellingFee`}
              id="sellingFee"
              type="number"
              step="0.01"
              defaultValue={DefaultVals.sellingFee}
              isInvalid={!!errors.sellingFee}
              {...register("sellingFee", {
                valueAsNumber: true,
                required: "Selling fee is required",
                min: {
                  value: 0,
                  message: "Selling fee must be ≥ 0.00",
                },
              })}
            />
            <Form.Control.Feedback type="invalid">
              {errors.sellingFee?.message}
            </Form.Control.Feedback>
          </Form.Group>
        </Col>
        <Col md={6}>
          <Form.Group className="mb-3">
            <Form.Label htmlFor="purchaseFee">Purchase Fee</Form.Label>
            <Form.Control
              data-testid={`${testid}-purchaseFee`}
              id="purchaseFee"
              type="number"
              step="0.01"
              defaultValue={DefaultVals.purchaseFee}
              isInvalid={!!errors.purchaseFee}
              {...register("purchaseFee", {
                valueAsNumber: true,
                required: "Purchase fee is required",
                min: {
                  value: 0,
                  message: "Purchase fee must be ≥ 0.00",
                },
              })}
            />
            <Form.Control.Feedback type="invalid">
              {errors.purchaseFee?.message}
            </Form.Control.Feedback>
          </Form.Group>
        </Col>
      </Row>

      <Row
        className="mt-1 flex justify-content-start"
        style={{ width: "80%" }}
        data-testid={`${testid}-r2`}
      >
        <Col md={4}>
          <Form.Group className="mb-3">
            <Form.Label htmlFor="degradationRate">Degradation Rate</Form.Label>
            <OverlayTrigger
              placement="bottom"
              overlay={
                <Tooltip>
                  This number controls the rate at which cow health decreases
                  when the number of cows in the game is greater than the
                  effective carrying capacity. The way in which the number is
                  used depends on the selected Health Update Formulas below.
                </Tooltip>
              }
              delay="100"
            >
              <Form.Control
                data-testid={`${testid}-degradationRate`}
                id="degradationRate"
                type="number"
                step="0.0001"
                defaultValue={DefaultVals.degradationRate}
                isInvalid={!!errors.degradationRate}
                {...register("degradationRate", {
                  valueAsNumber: true,
                  required: "Degradation rate is required",
                  min: { value: 0, message: "Degradation rate must be ≥ 0" },
                })}
              />
            </OverlayTrigger>
            <Form.Control.Feedback type="invalid">
              {errors.degradationRate?.message}
            </Form.Control.Feedback>
          </Form.Group>
        </Col>
        <Col md={4}>
          <Form.Group className="mb-3">
            <Form.Label htmlFor="carryingCapacity">
              Carrying Capacity
            </Form.Label>
            <OverlayTrigger
              placement="bottom"
              overlay={
                <Tooltip>
                  This is the minimum carrying capacity for the game; at least
                  this many cows may graze in the game regardless of the number
                  of players. If this number is zero, then only the Capacity Per
                  User is used to determine the actual carrying capacity.
                </Tooltip>
              }
              delay="100"
            >
              <Form.Control
                data-testid={`${testid}-carryingCapacity`}
                id="carryingCapacity"
                type="number"
                step="1"
                defaultValue={DefaultVals.carryingCapacity}
                isInvalid={!!errors.carryingCapacity}
                {...register("carryingCapacity", {
                  valueAsNumber: true,
                  required: "Carrying capacity is required",
                  min: { value: 1, message: "Carrying Capacity must be ≥ 1" },
                })}
              />
            </OverlayTrigger>

            <Form.Control.Feedback type="invalid">
              {errors.carryingCapacity?.message}
            </Form.Control.Feedback>
          </Form.Group>
        </Col>
        <Col md={4}>
          <Form.Group className="mb-3">
            <Form.Label htmlFor="capacityPerUser">Capacity Per User</Form.Label>
            <OverlayTrigger
              placement="bottom"
              overlay={
                <Tooltip>
                  When this number is greater than zero, the game will be able
                  to support at least this many cows per farmer; that is, the
                  effective carrying capacity of the game is the value of
                  Carrying Capacity, or Capacity Per User times the number of
                  Farmers, whichever is greater. If this number is zero, then
                  the Carrying Capacity is fixed regardless of the number of
                  users.
                </Tooltip>
              }
              delay="100"
            >
              <Form.Control
                data-testid={`${testid}-capacityPerUser`}
                id="capacityPerUser"
                type="number"
                step="1"
                defaultValue={defaultValuesData?.capacityPerUser}
                isInvalid={!!errors.capacityPerUser}
                {...register("capacityPerUser", {
                  valueAsNumber: true,
                  required: "Capacity Per User is required",
                })}
              />
            </OverlayTrigger>

            <Form.Control.Feedback type="invalid">
              {errors.capacityPerUser?.message}
            </Form.Control.Feedback>
          </Form.Group>
        </Col>
      </Row>

      <Row>
        <Form.Group
          className="mb-5"
          style={{ width: "300px", height: "50px" }}
          data-testid={`${testid}-r3`}
        >
          <Form.Label htmlFor="startingDate">Starting Date</Form.Label>
          <OverlayTrigger
            placement="top"
            overlay={
              <Tooltip>
                The first day of play: the game begins at midnight (00:00) at
                the start of this date.
              </Tooltip>
            }
            delay="5"
          >
            <Form.Control
              data-testid={`${testid}-startingDate`}
              id="startingDate"
              type="date"
              defaultValue={DefaultVals.startingDate}
              isInvalid={!!errors.startingDate}
              {...register("startingDate", {
                valueAsDate: true,
                validate: {
                  isPresent: (v) => !isNaN(v) || "Starting date is required",
                },
              })}
            />
          </OverlayTrigger>
          <Form.Control.Feedback type="invalid">
            {errors.startingDate?.message}
          </Form.Control.Feedback>
        </Form.Group>

        <Form.Group
          className="mb-5"
          style={{ width: "300px", height: "50px" }}
          data-testid={`${testid}-r4`}
        >
          <Form.Label htmlFor="lastDate">Last Date</Form.Label>
          <OverlayTrigger
            placement="top"
            overlay={
              <Tooltip>
                The last day of play: the game ends at midnight at the end of
                this date.
              </Tooltip>
            }
            delay="5"
          >
            <Form.Control
              data-testid={`${testid}-lastDate`}
              id="lastDate"
              type="date"
              defaultValue={DefaultVals.lastDate}
              isInvalid={!!errors.lastDate}
              {...register("lastDate", {
                valueAsDate: true,
                validate: {
                  isPresent: (v) => !isNaN(v) || "Last date is required",
                  isAfterStartingDate: (v) =>
                    v > getValues("startingDate") ||
                    "Last date must be after starting date",
                },
              })}
            />
          </OverlayTrigger>
          <Form.Control.Feedback type="invalid">
            {errors.lastDate?.message}
          </Form.Control.Feedback>
        </Form.Group>
      </Row>

      <h5>Health update formula</h5>
      <div className="border-bottom mb-4"></div>
      <Row>
        <Col md={6}>
          <HealthUpdateStrategiesDropdown
            formName={"aboveCapacityHealthUpdateStrategy"}
            displayName={"When above capacity"}
            initialValue={aboveStrategy}
            register={register}
            healthUpdateStrategies={healthUpdateStrategies}
          />
        </Col>
        <Col md={6}>
          <HealthUpdateStrategiesDropdown
            formName={"belowCapacityHealthUpdateStrategy"}
            displayName={"When below capacity"}
            initialValue={belowStrategy}
            register={register}
            healthUpdateStrategies={healthUpdateStrategies}
          />
        </Col>
      </Row>

      <Row>
        <Col>
          <Form.Group className="mb-3">
            <Form.Label htmlFor="showChat">Show Chat?</Form.Label>
            <OverlayTrigger
              placement="bottom"
              overlay={
                <Tooltip>
                  When checked, regular users will have access to the chat for
                  this game. When unchecked, only admins can see the chat for
                  this game.
                </Tooltip>
              }
              delay="100"
            >
              <Form.Check
                data-testid={`${testid}-showChat`}
                type="checkbox"
                id="showChat"
                {...register("showChat")}
              />
            </OverlayTrigger>
          </Form.Group>
        </Col>
      </Row>

      {canChooseOwner && owners && (
        <Row>
          <Col md={6}>
            <Form.Group className="mb-3" controlId="ownerId">
              <Form.Label>Owner</Form.Label>
              <Form.Select
                data-testid={`${testid}-ownerId`}
                /* Stryker disable next-line StringLiteral : with no owner, the first option has the value "", and React selects the first option when none has the value */
                value={gameOwnerId ?? ""}
                disabled={inCourse}
                onChange={(event) =>
                  setChosenOwnerId(Number(event.target.value))
                }
              >
                {gameOwnerId == null && (
                  <option value="">The course has no owner</option>
                )}
                {owners.people
                  .filter(
                    (person) => person.canOwn || person.id === gameOwnerId,
                  )
                  .map((person) => (
                    <option key={person.id} value={person.id}>
                      {person.fullName} ({person.email})
                    </option>
                  ))}
              </Form.Select>
              <Form.Text data-testid={`${testid}-ownerHelp`}>
                {inCourse
                  ? "A game in a course has the owner of the course. To choose another owner, choose No Course."
                  : "Only instructors and admins can be chosen."}
              </Form.Text>
            </Form.Group>
          </Col>
        </Row>
      )}

      <Row>
        <Col md={6}>
          <CourseSelectDropdown
            formName="courseId"
            displayName="Course"
            initialValue={modifiedGame.courseId}
            coursesUrl="/api/course/managed"
            coursesParams={ownOnlyParams}
            register={register}
            includeNoCourseOption
            testIdPrefix={testid}
          />
        </Col>
        <Col md={6}>
          <Form.Group className="mb-3">
            <Form.Label htmlFor="consentBriefingId">
              Consent briefing
            </Form.Label>
            <Form.Select
              id="consentBriefingId"
              data-testid={`${testid}-consentBriefingId`}
              /* useForm's defaultValues select the game's briefing */
              {...register("consentBriefingId")}
            >
              <option value="">No consent briefing</option>
              {initialGame?.consentBriefingId != null &&
                !briefingOptions.some(
                  (briefing) => briefing.id === initialGame.consentBriefingId,
                ) && (
                  <option value={initialGame.consentBriefingId}>
                    Current briefing {initialGame.consentBriefingId}
                  </option>
                )}
              {briefingOptions.map((briefing) => (
                <option key={briefing.id} value={briefing.id}>
                  {describeBriefing(briefing)}
                </option>
              ))}
            </Form.Select>
            <Form.Text data-testid={`${testid}-consentBriefingHelp`}>
              {briefingCleared &&
                !chosenBriefingId &&
                "The owner changed, so the briefing that you chose was taken off: a game can only get a briefing of its owner. "}
              {hasStoppedAsking &&
                `This game has stopped asking. To ask again, choose briefing ${newestBriefing.id}. `}
              {isAdmin &&
                "Only the briefings of the game's owner can be chosen. "}
              A briefing can be in only one game. To use the text of one that is
              in another game,{" "}
              <a
                href={viewPath("/admin/consent-briefings")}
                target="_blank"
                rel="noreferrer"
              >
                duplicate it
              </a>{" "}
              first.
            </Form.Text>
          </Form.Group>
        </Col>
      </Row>

      <Row className="mb-5">
        <Button
          type="submit"
          data-testid="GameForm-Submit-Button"
          className="pl-1 w-30 text-left"
          style={{ width: "30%" }}
        >
          {buttonLabel}
        </Button>
      </Row>
    </Form>
  );
}
export default GameForm;
