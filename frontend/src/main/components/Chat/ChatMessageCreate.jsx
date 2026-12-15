import React, { useRef } from "react";
import { Button, Form } from "react-bootstrap";
import { useForm } from "react-hook-form";
import { toast } from "react-toastify";

import { useBackendMutation } from "main/utils/useBackend";
import { sendErrorMessage } from "main/utils/chatCooldownUtils";

const ChatMessageCreate = ({ gameId, submitAction }) => {
  const testid = "ChatMessageCreate";
  const initialMessagePageSize = 10;

  const {
    register,
    formState: { errors },
    handleSubmit,
    reset,
    getValues,
  } = useForm();

  // True from when a message is sent until the server replies. The box stays
  // full during that time, so without this, pressing Enter twice quickly
  // would send the message twice. A ref changes at once; state would not
  // change until the next render.
  const isSending = useRef(false);

  const objectToAxiosParams = (newMessage) => ({
    // Stryker disable next-line all : axiosMock post test works when mutated
    url: `/api/chat/post?gameId=${newMessage.gameId}&content=${newMessage.content}`,
    method: "POST",
    data: newMessage,
  });

  // The backend includes bannedWord and cooldownSeconds only when the message
  // contained a banned word and the sender was just placed on a chat cooldown.
  const onSuccess = (response) => {
    if (response.bannedWord) {
      toast.warn(
        `Your chat message included a banned word ("${response.bannedWord}"). ` +
          `You have been placed on chat cooldown for the next ${response.cooldownSeconds} seconds.`,
      );
    }
  };

  // Replaces useBackendMutation's default error toast so that a cooldown
  // rejection shows the time remaining in minutes and seconds.
  const onError = (error) => {
    toast.error(sendErrorMessage(error));
  };

  const mutation = useBackendMutation(
    objectToAxiosParams,
    { onSuccess, onError },
    // Stryker disable all : hard to set up test for caching
    [`/api/chat/get?page=0&size=${initialMessagePageSize}&gameId=${gameId}`],
    // Stryker restore all
  );

  const sendMessage = async (data) => {
    if (isSending.current) {
      return;
    }
    isSending.current = true;
    const escapedContent = encodeURIComponent(data.message);
    const escapedGameId = encodeURIComponent(Number(gameId));
    const params = { content: escapedContent, gameId: escapedGameId };
    mutation.mutate(params, {
      // The box is cleared only after a successful send, so that a rejected
      // message (for example while on a chat cooldown) stays in the box. Text
      // typed while the message was being sent is kept too.
      onSuccess: () => {
        if (getValues("message") === data.message) {
          reset();
        }
      },
      onSettled: () => {
        isSending.current = false;
      },
    });
  };

  return (
    <Form
      data-testid={testid}
      onSubmit={(event) => handleSubmit(submitAction || sendMessage)(event)}
      style={{
        display: "flex",
        justifyContent: "space-between",
        alignItems: "center",
      }}
    >
      <Form.Control
        data-testid={`${testid}-Message`}
        id="message"
        type="text"
        {...register("message", { required: "Message cannot be empty" })}
      />
      <Form.Control.Feedback type="invalid">
        {errors.message?.message}
      </Form.Control.Feedback>
      <Button type="submit" data-testid={`${testid}-Send`}>
        Send
      </Button>
    </Form>
  );
};

export default ChatMessageCreate;
