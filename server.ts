import express from "express";
import { createServer as createViteServer } from "vite";
import path from "path";
import dotenv from "dotenv";
import { ANDROID_EXPORT_WHITELIST, buildDirectoryZipBuffer } from "./serverZip";

dotenv.config();

const app = express();
app.use(express.json());

app.get("/api/export-android", (_req, res) => {
  try {
    const androidPath = path.resolve(process.cwd(), "android");
    const zipBuf = buildDirectoryZipBuffer(
      "SwitchOS-Android",
      androidPath,
      ANDROID_EXPORT_WHITELIST
    );
    res.setHeader("Content-Type", "application/zip");
    res.setHeader(
      "Content-Disposition",
      'attachment; filename="SwitchOS-Android-Kotlin-Cpp.zip"'
    );
    res.send(zipBuf);
  } catch (err: any) {
    res.status(500).json({ error: err?.message || "Failed to export Android project" });
  }
});

async function startServer() {
  const isDevelopment =
    process.env.NODE_ENV === "development" ||
    process.argv.some((arg) => arg.endsWith("server.ts"));
  const port = process.env.PORT ? parseInt(process.env.PORT) : 3000;

  if (isDevelopment) {
    const vite = await createViteServer({
      server: { middlewareMode: true, hmr: false },
      appType: "spa",
    });
    app.use(vite.middlewares);
  } else {
    const distPath = path.resolve(process.cwd(), "dist");
    app.use(express.static(distPath));
    app.get("*", (_req, res) => {
      res.sendFile(path.join(distPath, "index.html"));
    });
  }

  app.listen(port, "127.0.0.1", () => {
    console.log(`Server running on http://localhost:${port}`);
  });
}

startServer();
