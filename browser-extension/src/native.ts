import { Client, Command, envelope, HOST, unwrap } from "./protocol";
type NativeEvent<T extends (...args: any[]) => void> = {
  addListener(fn: T): void;
  removeListener(fn: T): void;
};
type NativePort = {
  postMessage(value: unknown): void;
  disconnect(): void;
  onMessage: NativeEvent<(value: unknown) => void>;
  onDisconnect: NativeEvent<() => void>;
};
type Runtime = {
  connectNative(name: string): NativePort;
  lastError?: { message?: string };
};
export function nativeClient(): Client {
  let port: NativePort | null = null,
    tail: Promise<unknown> = Promise.resolve(),
    closed = false;
  const rt = () => {
    const global = globalThis as typeof globalThis & {
      chrome?: { runtime: Runtime };
      browser?: { runtime: Runtime };
    };
    return global.browser?.runtime ?? global.chrome?.runtime;
  };
  const connect = () => {
    if (closed) throw new Error("Connection closed");
    if (port) return port;
    const runtime = rt();
    if (!runtime?.connectNative)
      throw new Error("Install the browser extension to connect");
    const opened = runtime.connectNative(HOST);
    port = opened;
    opened.onDisconnect.addListener(() => {
      void runtime.lastError;
      if (port === opened) port = null;
    });
    return opened;
  };
  const execute = <T>(command: Command): Promise<T> =>
    new Promise((resolve, reject) => {
      let opened: NativePort;
      try {
        opened = connect();
      } catch (e) {
        reject(e);
        return;
      }
      let timer: ReturnType<typeof setTimeout>;
      function clean() {
        clearTimeout(timer);
        opened.onMessage.removeListener(onMessage);
        opened.onDisconnect.removeListener(onDisconnect);
      }
      function onMessage(value: unknown) {
        clean();
        try {
          resolve(unwrap<T>(value));
        } catch (e) {
          reject(e);
        }
      }
      function onDisconnect() {
        clean();
        void rt()?.lastError;
        reject(
          new Error(
            "Open Nothing Player and enable Browser connection in Settings.",
          ),
        );
      }
      opened.onMessage.addListener(onMessage);
      opened.onDisconnect.addListener(onDisconnect);
      timer = setTimeout(() => {
        clean();
        if (port === opened) port = null;
        try {
          opened.disconnect();
        } catch {}
        reject(new Error("Nothing Player did not respond"));
      }, 4500);
      try {
        opened.postMessage(envelope(command));
      } catch (e) {
        clean();
        if (port === opened) port = null;
        reject(e);
      }
    });
  return {
    request<T>(command: Command) {
      const pending = tail.then(() => execute<T>(command));
      tail = pending.catch(() => undefined);
      return pending;
    },
    close() {
      closed = true;
      try {
        port?.disconnect();
      } catch {}
      port = null;
    },
  };
}
