import React from "react";
import { createRoot } from "react-dom/client";
import { App } from "./App";
import { nativeClient } from "./native";
createRoot(document.getElementById("root")!).render(
  <App client={nativeClient()} />,
);
