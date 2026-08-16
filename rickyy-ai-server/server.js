require("dotenv").config();

const express = require("express");
const cors = require("cors");

const assistantRoute = require("./routes/assistant");

const app = express();
const PORT = process.env.PORT || 3000;

app.use(cors());
app.use(express.json({ limit: "1mb" }));

app.get("/", (req, res) => {
    res.json({
        success: true,
        app: "Rickyy AI Server",
        version: "1.0.0",
        status: "running"
    });
});

app.use("/api", assistantRoute);

app.use((req, res) => {
    res.status(404).json({
        success: false,
        message: "Route not found"
    });
});

app.listen(PORT, "0.0.0.0", () => {
    console.log("=================================");
    console.log(" Rickyy AI Server Started");
    console.log(` Listening on 0.0.0.0:${PORT}`);
    console.log(` API: /api/assistant`);
    console.log(` Command API: /api/command`);
    console.log("=================================");
});