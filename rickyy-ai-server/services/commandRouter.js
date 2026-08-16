const { classifyOpenAI } = require("../providers/openaiProvider");
const { classifyGemini } = require("../providers/geminiProvider");

function cleanResult(value) {
    if (!value) throw new Error("Empty command classification");
    let text = String(value).trim();
    text = text.replace(/^```(?:json)?/i, "").replace(/```$/i, "").trim();
    const first = text.indexOf("{");
    const last = text.lastIndexOf("}");
    if (first >= 0 && last > first) text = text.slice(first, last + 1);
    const result = JSON.parse(text);
    return {
        success: true,
        action: String(result.action || "NONE").toUpperCase(),
        target: result.target ? String(result.target) : "",
        message: result.message ? String(result.message) : "",
        volume: Number.isFinite(Number(result.volume)) ? Number(result.volume) : null,
        answer: result.answer ? String(result.answer) : ""
    };
}

async function classifyCommand(command) {
    try {
        return cleanResult(await classifyOpenAI(command));
    } catch (openAIError) {
        console.error("OpenAI command classifier failed:", openAIError.message);
        return cleanResult(await classifyGemini(command));
    }
}

module.exports = { classifyCommand };
