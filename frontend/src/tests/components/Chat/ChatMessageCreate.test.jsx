import React from "react";
import {
  act,
  render,
  fireEvent,
  screen,
  waitFor,
} from "@testing-library/react";
import ChatMessageCreate from "main/components/Chat/ChatMessageCreate";
import { chatMessageFixtures } from "fixtures/chatMessageFixtures";
import { QueryClient, QueryClientProvider } from "react-query";
import AxiosMockAdapter from "axios-mock-adapter";
import axios from "axios";
import { vi } from "vitest";

const mockToastWarn = vi.fn();
const mockToastError = vi.fn();
vi.mock("react-toastify", async (importOriginal) => {
  const originalModule = await importOriginal();
  return {
    __esModule: true,
    ...originalModule,
    toast: {
      ...originalModule.toast,
      warn: (message) => mockToastWarn(message),
      error: (message) => mockToastError(message),
    },
  };
});

describe("ChatMessageCreate", () => {
  const gameId = 1;

  const axiosMock = new AxiosMockAdapter(axios);
  const queryClient = new QueryClient();

  beforeEach(() => {
    mockToastWarn.mockClear();
    mockToastError.mockClear();
    axiosMock.reset();
    axiosMock.resetHistory();
    axiosMock
      .onGet("/api/chat/get")
      .reply(200, { content: chatMessageFixtures.oneChatMessage });
  });

  test("renders without crashing", async () => {
    // arrange
    const submitAction = vi.fn();

    //act
    render(
      <QueryClientProvider client={queryClient}>
        <ChatMessageCreate submitAction={submitAction} />
      </QueryClientProvider>,
    );

    //assert

    await waitFor(() => {
      expect(screen.getByText(/Send/)).toBeInTheDocument();
    });

    expect(screen.getByTestId("ChatMessageCreate-Message")).toBeInTheDocument();
    expect(screen.getByTestId("ChatMessageCreate-Send")).toBeInTheDocument();

    expect(screen.getByTestId("ChatMessageCreate")).toHaveStyle(
      "display: flex",
    );
    expect(screen.getByTestId("ChatMessageCreate")).toHaveStyle(
      "justifyContent: space-between",
    );
    expect(screen.getByTestId("ChatMessageCreate")).toHaveStyle(
      "alignItems: center",
    );
  });

  test("shows an error when the message input is empty", async () => {
    // arrange
    const submitAction = vi.fn();

    //act
    render(
      <QueryClientProvider client={queryClient}>
        <ChatMessageCreate submitAction={submitAction} />
      </QueryClientProvider>,
    );

    //assert
    const sendButton = screen.getByTestId("ChatMessageCreate-Send");

    fireEvent.click(sendButton);

    await waitFor(() => {
      expect(screen.getByText("Message cannot be empty")).toBeInTheDocument();
    });
  });

  test("calls the correct submit action on successful submission", async () => {
    // arrange
    const submitAction = vi.fn();
    const messageText = "Hello, World!";

    //act
    render(
      <QueryClientProvider client={queryClient}>
        <ChatMessageCreate submitAction={submitAction} />
      </QueryClientProvider>,
    );

    const messageInput = screen.getByTestId("ChatMessageCreate-Message");
    const sendButton = screen.getByTestId("ChatMessageCreate-Send");

    fireEvent.change(messageInput, { target: { value: messageText } });
    fireEvent.click(sendButton);

    // Wait for submit action to be called
    await waitFor(() => {
      expect(submitAction).toHaveBeenCalledTimes(1);
    });
  });

  test("When you fill in the message form and click submit, the right things happen", async () => {
    const messageText = "Hello World";
    const expectedMessage = {
      content: "Hello%20World",
      gameId: "1",
    };

    axiosMock
      .onPost("/api/chat/post?gameId=1&content=Hello%20World")
      .reply(200, chatMessageFixtures.oneChatMessage[0]);

    render(
      <QueryClientProvider client={queryClient}>
        <ChatMessageCreate gameId={gameId} />
      </QueryClientProvider>,
    );

    await waitFor(() => {
      expect(screen.getByText(/Send/)).toBeInTheDocument();
    });

    const messageInput = screen.getByTestId("ChatMessageCreate-Message");
    const sendButton = screen.getByTestId("ChatMessageCreate-Send");

    fireEvent.change(messageInput, { target: { value: messageText } });
    fireEvent.click(sendButton);

    await waitFor(() => expect(axiosMock.history.post.length).toBe(1));

    expect(axiosMock.history.post[0].data).toEqual(
      JSON.stringify(expectedMessage),
    );

    await waitFor(() => expect(messageInput.value).toEqual(""));
    expect(mockToastWarn).not.toHaveBeenCalled();
    expect(mockToastError).not.toHaveBeenCalled();
  });

  test("shows a cooldown toast when the message contained a banned word", async () => {
    axiosMock.onPost("/api/chat/post?gameId=1&content=oh%20darn").reply(200, {
      ...chatMessageFixtures.oneChatMessage[0],
      message: "oh darn",
      bannedWord: "darn",
      cooldownSeconds: 300,
    });

    render(
      <QueryClientProvider client={queryClient}>
        <ChatMessageCreate gameId={gameId} />
      </QueryClientProvider>,
    );

    fireEvent.change(screen.getByTestId("ChatMessageCreate-Message"), {
      target: { value: "oh darn" },
    });
    fireEvent.click(screen.getByTestId("ChatMessageCreate-Send"));

    await waitFor(() => expect(mockToastWarn).toHaveBeenCalledTimes(1));
    expect(mockToastWarn).toHaveBeenCalledWith(
      'Your chat message included a banned word ("darn"). You have been placed on chat cooldown for the next 300 seconds.',
    );
  });

  describe("while a message is being sent", () => {
    const postUrl = "/api/chat/post?gameId=1&content=Hello%20World";

    // Renders the form and sends "Hello World". The reply is held back until
    // the returned reply function is called.
    const sendHelloAndHoldReply = async () => {
      let reply;
      axiosMock.onPost(postUrl).reply(
        () =>
          new Promise((resolve) => {
            reply = (status, body) => resolve([status, body]);
          }),
      );
      render(
        <QueryClientProvider client={queryClient}>
          <ChatMessageCreate gameId={gameId} />
        </QueryClientProvider>,
      );
      const messageInput = screen.getByTestId("ChatMessageCreate-Message");
      const sendButton = screen.getByTestId("ChatMessageCreate-Send");
      fireEvent.change(messageInput, { target: { value: "Hello World" } });
      return { messageInput, sendButton, reply: (...args) => reply(...args) };
    };

    test("sending twice quickly sends the message once", async () => {
      const { messageInput, sendButton, reply } = await sendHelloAndHoldReply();

      fireEvent.click(sendButton);
      fireEvent.click(sendButton);
      await waitFor(() => expect(axiosMock.history.post.length).toBe(1));
      expect(messageInput.value).toEqual("Hello World");

      fireEvent.click(sendButton);
      await act(async () => {
        reply(200, chatMessageFixtures.oneChatMessage[0]);
      });

      await waitFor(() => expect(messageInput.value).toEqual(""));
      expect(axiosMock.history.post.length).toBe(1);
    });

    test("text typed while waiting is kept", async () => {
      const { messageInput, sendButton, reply } = await sendHelloAndHoldReply();

      fireEvent.click(sendButton);
      await waitFor(() => expect(axiosMock.history.post.length).toBe(1));
      fireEvent.change(messageInput, { target: { value: "Next message" } });
      await act(async () => {
        reply(200, {
          ...chatMessageFixtures.oneChatMessage[0],
          bannedWord: "darn",
          cooldownSeconds: 300,
        });
      });

      // The toast shows that the reply has been handled
      await waitFor(() => expect(mockToastWarn).toHaveBeenCalledTimes(1));
      expect(messageInput.value).toEqual("Next message");
    });

    test.each([
      ["succeeds", 200],
      ["fails", 403],
    ])("another message can be sent after one %s", async (_label, status) => {
      const { messageInput, sendButton, reply } = await sendHelloAndHoldReply();
      axiosMock
        .onPost("/api/chat/post?gameId=1&content=Again")
        .reply(200, chatMessageFixtures.oneChatMessage[0]);

      fireEvent.click(sendButton);
      await waitFor(() => expect(axiosMock.history.post.length).toBe(1));
      await act(async () => {
        reply(status, {});
      });
      await waitFor(() =>
        expect(messageInput.value).toEqual(status === 200 ? "" : "Hello World"),
      );

      fireEvent.change(messageInput, { target: { value: "Again" } });
      fireEvent.click(sendButton);

      await waitFor(() => expect(axiosMock.history.post.length).toBe(2));
      await waitFor(() => expect(messageInput.value).toEqual(""));
    });
  });

  describe("send errors", () => {
    const postUrl = "/api/chat/post?gameId=1&content=Hello%20World";

    const sendHello = async () => {
      render(
        <QueryClientProvider client={queryClient}>
          <ChatMessageCreate gameId={gameId} />
        </QueryClientProvider>,
      );
      const messageInput = screen.getByTestId("ChatMessageCreate-Message");
      fireEvent.change(messageInput, { target: { value: "Hello World" } });
      fireEvent.click(screen.getByTestId("ChatMessageCreate-Send"));
      await waitFor(() => expect(axiosMock.history.post.length).toBe(1));
      return messageInput;
    };

    test("shows a cooldown popup with the remaining time and keeps the typed message", async () => {
      axiosMock.onPost(postUrl).reply(403, {
        message: "You are on a chat cooldown for 125 more seconds",
      });

      const messageInput = await sendHello();

      await waitFor(() =>
        expect(mockToastError).toHaveBeenCalledWith(
          "You are on a chat cooldown. You can send messages again in 2 minutes 5 seconds.",
        ),
      );
      expect(mockToastError).toHaveBeenCalledTimes(1);
      expect(mockToastWarn).not.toHaveBeenCalled();
      expect(messageInput.value).toEqual("Hello World");
    });

    test("shows the backend message for other errors and keeps the typed message", async () => {
      axiosMock.onPost(postUrl).reply(403, {
        message: "User is not in this game",
      });

      const messageInput = await sendHello();

      await waitFor(() =>
        expect(mockToastError).toHaveBeenCalledWith("User is not in this game"),
      );
      expect(mockToastError).toHaveBeenCalledTimes(1);
      expect(messageInput.value).toEqual("Hello World");
    });

    test("shows a generic message when the error response has no message", async () => {
      axiosMock.onPost(postUrl).reply(403);

      await sendHello();

      await waitFor(() =>
        expect(mockToastError).toHaveBeenCalledWith("Unable to send message."),
      );
    });

    test("shows a generic message on a network error with no response", async () => {
      axiosMock.onPost(postUrl).networkError();

      await sendHello();

      await waitFor(() =>
        expect(mockToastError).toHaveBeenCalledWith("Unable to send message."),
      );
    });
  });
});
