const express = require("express");
const { askAI } = require("../services/aiRouter");
const { classifyCommand } = require("../services/commandRouter");

const router = express.Router();


router.post("/command", async (req, res) => {
    try {
        const command = String(req.body?.question || "").trim();
        if (!command) return res.status(400).json({ success: false, action: "NONE", answer: "Command is required." });
        const result = await classifyCommand(command);
        return res.status(200).json(result);
    } catch (error) {
        console.error("Command classifier error:", error.message);
        return res.status(500).json({ success: false, action: "NONE", answer: "Command classifier unavailable." });
    }
});

router.post("/assistant", async (req, res) => {
    try {
        const question = String(req.body?.question || "").trim();

        if (!question) {
            return res.status(400).json({
                success: false,
                answer: "Question is required."
            });
        }

        console.log("User question:", question);

        const result = await askAI(question);

        console.log(`${result.provider} answer:`, result.answer);

        return res.status(200).json({
            success: true,
            provider: result.provider,
            answer: result.answer
        });

    } catch (error) {
        console.error("Assistant error:", error.message);

        return res.status(500).json({
            success: false,
            provider: "none",
            answer: "Sorry machaa, AI services ippudu response ivvalekapothunnayi.",
            error: error.message
        });
    }
});

module.exports = router;