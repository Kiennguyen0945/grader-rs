import { Client, type IMessage, type StompSubscription } from '@stomp/stompjs';
import { getToken } from './api';
import { isDemo } from './dev/demo';
import type { SubmissionStatus } from './types';

export type WsConnectionState = 'connected' | 'connecting' | 'disconnected';

export interface SubmissionStatusEvent {
  submissionId: number;
  gradingRunId: number;
  submissionStatus: SubmissionStatus;
  gradingRunStatus: string;
  grade: number | null;
}

type StateListener = (state: WsConnectionState) => void;
type EventHandler = (event: SubmissionStatusEvent) => void;

interface ActiveSub {
  topic: string;
  handler: EventHandler;
  stompSub: StompSubscription | null;
}

let client: Client | null = null;
let state: WsConnectionState = 'disconnected';
const stateListeners = new Set<StateListener>();
const activeSubs = new Set<ActiveSub>();

function setState(next: WsConnectionState) {
  if (state === next) return;
  state = next;
  for (const listener of stateListeners) {
    listener(state);
  }
}

function wsBrokerUrl(): string {
  const proto = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
  return `${proto}//${window.location.host}/ws`;
}

function attachSubscription(entry: ActiveSub) {
  if (!client || !client.connected) return;
  if (entry.stompSub) return;
  entry.stompSub = client.subscribe(entry.topic, (frame: IMessage) => {
    try {
      const payload = JSON.parse(frame.body) as SubmissionStatusEvent;
      entry.handler(payload);
    } catch {
      // ignore malformed frames
    }
  });
}

function ensureClient(): Client | null {
  if (isDemo()) return null;
  const token = getToken();
  if (!token) return null;

  if (client) {
    if (!client.active) {
      setState('connecting');
      client.activate();
    }
    return client;
  }

  setState('connecting');
  const nextClient = new Client({
    brokerURL: wsBrokerUrl(),
    reconnectDelay: 2500,
    heartbeatIncoming: 10000,
    heartbeatOutgoing: 10000,
    beforeConnect: () => {
      const latestToken = getToken();
      nextClient.connectHeaders = latestToken ? { Authorization: `Bearer ${latestToken}` } : {};
      setState('connecting');
    },
    onConnect: () => {
      setState('connected');
      for (const entry of activeSubs) {
        entry.stompSub = null;
        attachSubscription(entry);
      }
    },
    onDisconnect: () => {
      for (const entry of activeSubs) {
        entry.stompSub = null;
      }
      setState('disconnected');
    },
    onWebSocketClose: () => {
      for (const entry of activeSubs) {
        entry.stompSub = null;
      }
      if (nextClient.active) {
        setState('connecting');
      } else {
        setState('disconnected');
      }
    },
    onStompError: () => {
      setState('disconnected');
    },
  });

  client = nextClient;
  nextClient.activate();
  return nextClient;
}

if (typeof window !== 'undefined') {
  window.addEventListener('auth:unauthorized', () => {
    disconnectWs();
  });
}

export function disconnectWs() {
  for (const entry of activeSubs) {
    entry.stompSub = null;
  }
  if (client) {
    const prev = client;
    client = null;
    prev.deactivate().catch(() => {});
  }
  setState('disconnected');
}

export function getWsState(): WsConnectionState {
  return state;
}

export function subscribeWsState(listener: StateListener): () => void {
  stateListeners.add(listener);
  ensureClient();
  listener(state);
  return () => {
    stateListeners.delete(listener);
  };
}

export function subscribeSubmissionStatus(
  submissionId: number,
  handler: EventHandler,
): () => void {
  if (isDemo()) return () => {};
  const entry: ActiveSub = {
    topic: `/topic/submissions/${submissionId}`,
    handler,
    stompSub: null,
  };
  activeSubs.add(entry);
  ensureClient();
  attachSubscription(entry);

  return () => {
    activeSubs.delete(entry);
    if (entry.stompSub) {
      try {
        entry.stompSub.unsubscribe();
      } catch {
        // already closed
      }
      entry.stompSub = null;
    }
  };
}
