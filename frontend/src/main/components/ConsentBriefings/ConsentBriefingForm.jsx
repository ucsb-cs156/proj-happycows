import { useEffect, useMemo, useRef } from "react";
import { Button, Form } from "react-bootstrap";
import { useForm, useWatch } from "react-hook-form";
import { consentBriefingSections } from "./consentBriefingFields";

const emptyContents = () => ({
  title: "",
  ...Object.fromEntries(
    consentBriefingSections.map(({ key }) => [
      key,
      { text: "", notApplicable: false },
    ]),
  ),
});

const toContents = (values) => ({
  title: values.title,
  ...Object.fromEntries(
    consentBriefingSections.map(({ key }) => [
      key,
      {
        text: values[key].text,
        notApplicable: values[key].notApplicable,
      },
    ]),
  ),
});

function ConsentBriefingForm({
  initialContents,
  onSubmit,
  onChange,
  submitText = "Save",
  disabled = false,
}) {
  const defaultValues = useMemo(
    () => ({
      ...emptyContents(),
      ...(initialContents ?? {}),
      ...Object.fromEntries(
        consentBriefingSections.map(({ key }) => [
          key,
          {
            text: initialContents?.[key]?.text ?? "",
            notApplicable: initialContents?.[key]?.notApplicable ?? false,
          },
        ]),
      ),
    }),
    [initialContents],
  );
  const {
    control,
    register,
    handleSubmit,
    reset,
    setValue,
    formState: { errors },
  } = useForm({ defaultValues });
  const onChangeRef = useRef(onChange);
  const watchedValues = useWatch({ control });
  const currentContents = useMemo(
    () => toContents(watchedValues),
    [watchedValues],
  );
  const currentContentsJson = JSON.stringify(currentContents);

  useEffect(() => {
    if (initialContents) {
      reset(defaultValues);
    }
  }, [defaultValues, initialContents, reset]);

  useEffect(() => {
    onChangeRef.current = onChange;
  }, [onChange]);

  useEffect(() => {
    onChangeRef.current?.(JSON.parse(currentContentsJson));
  }, [currentContentsJson]);

  const onValidSubmit = (values) => {
    onSubmit?.(toContents(values));
  };

  return (
    <Form onSubmit={handleSubmit(onValidSubmit)}>
      <div
        className="alert alert-warning"
        role="note"
        data-testid="ConsentBriefingForm-hsc-warning"
      >
        Sample language and examples are illustrative only and have NOT been
        reviewed or approved by the Human Subjects Committee (HSC). Customize
        this briefing and obtain HSC approval or an exemption determination
        before using it for research.
      </div>
      <Form.Group className="mb-3">
        <Form.Label htmlFor="consentBriefing-title">Briefing title</Form.Label>
        <Form.Control
          id="consentBriefing-title"
          data-testid="ConsentBriefingForm-title"
          isInvalid={Boolean(errors.title)}
          disabled={disabled}
          {...register("title", { required: "A briefing title is required." })}
        />
        <Form.Control.Feedback type="invalid">
          {errors.title?.message}
        </Form.Control.Feedback>
      </Form.Group>

      {consentBriefingSections.map(
        ({ key, label, guidance, example }, index) => {
          return (
            <Form.Group className="mb-3" key={key}>
              <Form.Label htmlFor={`consentBriefing-${key}`}>
                {`46.116(b)(${index + 1}): ${label}`}
              </Form.Label>
              <Form.Text className="d-block mb-2">
                {guidance}
                {example && (
                  <span>
                    {" Example: "}
                    {example}
                  </span>
                )}
              </Form.Text>
              {example && (
                <Button
                  type="button"
                  variant="outline-secondary"
                  size="sm"
                  className="mb-2"
                  data-testid={`ConsentBriefingForm-${key}-useExample`}
                  disabled={disabled}
                  onClick={() =>
                    setValue(`${key}.text`, example, {
                      shouldDirty: true,
                      shouldTouch: true,
                    })
                  }
                >
                  Use example
                </Button>
              )}
              <Form.Control
                as="textarea"
                id={`consentBriefing-${key}`}
                data-testid={`ConsentBriefingForm-${key}-text`}
                rows={4}
                disabled={disabled}
                {...register(`${key}.text`)}
              />
              <Form.Check
                id={`consentBriefing-${key}-notApplicable`}
                data-testid={`ConsentBriefingForm-${key}-notApplicable`}
                className="mt-2"
                type="checkbox"
                label="Not applicable"
                disabled={disabled}
                {...register(`${key}.notApplicable`)}
              />
            </Form.Group>
          );
        },
      )}

      <Button
        type="submit"
        data-testid="ConsentBriefingForm-submit"
        disabled={disabled}
      >
        {submitText}
      </Button>
    </Form>
  );
}

export default ConsentBriefingForm;
