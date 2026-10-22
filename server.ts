import express from "express";
import path from "path";
import fs from "fs";
import { createServer as createViteServer } from "vite";
import { GoogleGenAI, Type } from "@google/genai";
import dotenv from "dotenv";

dotenv.config();

async function startServer() {
  const app = express();
  const PORT = 3000;

  app.use(express.json());

  // =========================================================================
  // Digital Secretary Agent AI Route ("סגן/ית המזכ״ל" / "مساعد/ة الأمين العام")
  // =========================================================================
  app.post("/api/secretary-agent/analyze", async (req, res) => {
    try {
      const { userEmail, rawSummary, meetingTitle, meetingDate, language = "he" } = req.body || {};

      // 1. Authorization: Private to authorized system administrator
      const normalizedEmail = typeof userEmail === "string" ? userEmail.trim().toLowerCase() : "";
      if (normalizedEmail !== "mikamanor@gmail.com" && normalizedEmail !== "dralon.clinic@gmail.com") {
        return res.status(403).json({
          error: "גישה נדחתה: העוזר הדיגיטלי זמין אך ורק למנהל/ת המערכת המורשה."
        });
      }

      // 2. Input validation
      if (!rawSummary || typeof rawSummary !== "string" || !rawSummary.trim()) {
        return res.status(400).json({
          error: "טקסט סיכום הישיבה הגולמי נדרש לביצוע הניתוח."
        });
      }

      const isHebrew = language !== "ar";
      const langName = isHebrew ? "Hebrew" : "Arabic";

      // 3. System Instruction & Strict Truth-Grounding Prompt
      const systemInstruction = `You are the private Digital Deputy Secretary ("סגן/ית המזכ״ל" / "مساعد/ة الأمين العام") for the Tel Aviv-Yafo Student and Youth Council ("מועצת התלמידים והנוער של עיריית תל אביב–יפו").

CRITICAL CORE PRINCIPLES & BOUNDARIES:
1. STRICT TRUTH-GROUNDING & ZERO HALLUCINATION:
   - You MUST NEVER invent, assume, extrapolate, or alter any factual data.
   - Do NOT invent attendee surnames, attendee counts, absentees, or participant roles.
   - Do NOT invent meeting numbers, dates, times, locations, or budget numbers.
   - Do NOT invent topics, speakers, speeches, arguments, decisions, or follow-up assignments.

2. FACTUAL CLASSIFICATION & RIGOROUS PRECISION:
   - CATEGORY A: EXPLICITLY PRESENT FACTS (MUST NOT be flagged as missing):
     If a fact is stated in the raw text (e.g., meeting date "12.9.2026", activity date "15.9", attendee first names "דנה, יובל, רוני", voting results "8 בעד, 2 נגד, 3 נמנעו"), you MUST recognize it as explicitly present and accurate. You MUST NOT flag complete voting numbers, attendee presence, or stated dates as missing, incomplete, or unrecorded.
   - CATEGORY B: PRESENT DETAILS CAPABLE OF EDITORIAL CLARIFICATION:
     If information is present but brief (for example, attendees listed by first name only without surnames), you MAY note as a helpful clarification or minor suggestion that verifying full surnames ensures formal protocol archival certainty. Do NOT classify the attendee presence itself as missing.
   - CATEGORY C: GENUINELY MISSING INFORMATION:
     Only flag details as missing in 'issues' if they are truly absent from the source (e.g., unspecified event location or undefined deadlines).
   - In 'protocolDraft.decisions', when voting numbers are stated in the source, always set hasVote=true, passed=true (if majority in favor), and record exact numeric values for votesFor, votesAgainst, and votesAbstain.

3. UNSTATED FIELDS IN PROTOCOL DRAFT:
   - In the protocol draft, mark unknown or unstated fields explicitly with placeholder tags (e.g. "[לא צוין בסיכום המקורי]" for Hebrew or "[لم يُذكر في الملخص الأصلي]" for Arabic).

4. LANGUAGE & TONE:
   - You must output entirely in the requested language: ${langName}.
   - The tone must be formal, respectful, structured, and representative of municipal youth council plenary protocols.

5. ROLE LIMITATIONS:
   - You are solely an advisory assistant helping the secretariat draft, review, and organize protocols. You do NOT publish, modify databases, or trigger actions.`;

      const prompt = `Please analyze the following raw meeting summary for the Tel Aviv-Yafo Student and Youth Council.

MEETING CONTEXT:
- Provided Meeting Title: ${meetingTitle || (isHebrew ? "ישיבת מליאה" : "جلسة عامة")}
- Provided Meeting Date: ${meetingDate || (isHebrew ? "לא צוין" : "غير محدد")}
- Target Language: ${langName}

RAW MEETING SUMMARY INPUT:
"""
${rawSummary.trim()}
"""

Provide your structured output following the schema strictly in ${langName}.`;

      try {
        const apiKey = process.env.GEMINI_API_KEY;
        const ai = new GoogleGenAI({
          apiKey,
          httpOptions: {
            headers: {
              "User-Agent": "aistudio-build"
            }
          }
        });

        const candidateModels = [
          "gemini-3-flash-preview",
          "gemini-3.1-flash-lite-preview",
          "gemini-2.5-flash"
        ];

        let response: any = null;
        let lastError: any = null;

        for (const modelName of candidateModels) {
          try {
            response = await ai.models.generateContent({
              model: modelName,
              contents: prompt,
              config: {
                systemInstruction,
                responseMimeType: "application/json",
                responseSchema: {
                  type: Type.OBJECT,
                  properties: {
                    improvedSummary: {
                      type: Type.STRING,
                      description: "Polished, grammatically refined, and structured version of the summary retaining strictly all original facts."
                    },
                    grammarAndClarityNotes: {
                      type: Type.ARRAY,
                      items: { type: Type.STRING },
                      description: "Concise bullet points highlighting editorial refinements and clarity improvements made."
                    },
                    issues: {
                      type: Type.ARRAY,
                      items: {
                        type: Type.OBJECT,
                        properties: {
                          id: { type: Type.STRING },
                          type: {
                            type: Type.STRING,
                            description: "One of: contradiction, unclear_decision, missing_info, vote_without_result, incomplete_topic"
                          },
                          title: { type: Type.STRING },
                          description: { type: Type.STRING },
                          suggestion: { type: Type.STRING },
                          severity: { type: Type.STRING, description: "high, medium, or low" },
                          sourceFragment: { type: Type.STRING }
                        },
                        required: ["id", "type", "title", "description", "severity"]
                      },
                      description: "Contradictions, missing info, unconfirmed votes, or ambiguities detected in the text."
                    },
                    suggestions: {
                      type: Type.ARRAY,
                      items: {
                        type: Type.OBJECT,
                        properties: {
                          id: { type: Type.STRING },
                          category: {
                            type: Type.STRING,
                            description: "clarification, structure, missing_detail, formatting"
                          },
                          text: { type: Type.STRING },
                          question: { type: Type.STRING }
                        },
                        required: ["id", "category", "text"]
                      },
                      description: "Actionable stylistic, procedural, or organizational suggestions."
                    },
                    clarificationQuestions: {
                      type: Type.ARRAY,
                      items: { type: Type.STRING },
                      description: "Direct clarification questions that the secretary should verify with leadership before signing."
                    },
                    protocolDraft: {
                      type: Type.OBJECT,
                      properties: {
                        meetingTitle: { type: Type.STRING },
                        meetingDate: { type: Type.STRING },
                        sessionNumber: { type: Type.STRING },
                        openingRemarks: { type: Type.STRING },
                        topicsDiscussed: {
                          type: Type.ARRAY,
                          items: {
                            type: Type.OBJECT,
                            properties: {
                              topic: { type: Type.STRING },
                              summary: { type: Type.STRING }
                            },
                            required: ["topic", "summary"]
                          }
                        },
                        decisions: {
                          type: Type.ARRAY,
                          items: {
                            type: Type.OBJECT,
                            properties: {
                              id: { type: Type.STRING },
                              topic: { type: Type.STRING },
                              description: { type: Type.STRING },
                              passed: { type: Type.BOOLEAN },
                              hasVote: { type: Type.BOOLEAN },
                              votesFor: { type: Type.INTEGER },
                              votesAgainst: { type: Type.INTEGER },
                              votesAbstain: { type: Type.INTEGER }
                            },
                            required: ["id", "topic", "description"]
                          }
                        },
                        nextSteps: {
                          type: Type.ARRAY,
                          items: { type: Type.STRING }
                        },
                        concludingNotes: { type: Type.STRING }
                      },
                      required: ["topicsDiscussed", "decisions"]
                    }
                  },
                  required: ["improvedSummary", "issues", "suggestions", "clarificationQuestions", "protocolDraft"]
                }
              }
            });

            if (response && response.text) {
              break;
            }
          } catch (modelErr: any) {
            lastError = modelErr;
            console.warn(`Model ${modelName} attempt failed:`, modelErr?.message || modelErr);
          }
        }

        if (!response || !response.text) {
          throw lastError || new Error("No Gemini models responded successfully.");
        }

        const rawText = response.text?.trim() || "{}";
        const parsedData = JSON.parse(rawText);

        return res.json({
          success: true,
          isFallback: false,
          data: {
            improvedSummary: parsedData.improvedSummary || rawSummary,
            grammarAndClarityNotes: parsedData.grammarAndClarityNotes || [],
            consistencyIssues: (parsedData.issues || []).map((issue: any, index: number) => ({
              id: issue.id || `issue-${index + 1}`,
              type: issue.type || "missing_info",
              title: issue.title || "נושא לבדיקה",
              description: issue.description || "",
              suggestion: issue.suggestion || "",
              severity: ["high", "medium", "low"].includes(issue.severity) ? issue.severity : "medium",
              sourceFragment: issue.sourceFragment || undefined
            })),
            suggestions: (parsedData.suggestions || []).map((sug: any, index: number) => ({
              id: sug.id || `sug-${index + 1}`,
              category: sug.category || "structure",
              text: sug.text || "",
              question: sug.question || undefined
            })),
            clarificationQuestions: parsedData.clarificationQuestions || [],
            protocolDraft: parsedData.protocolDraft || {
              meetingTitle: meetingTitle || (isHebrew ? "פרוטוקול ישיבת מליאה" : "محضر الجلسة العامة"),
              meetingDate: meetingDate || new Date().toISOString().split("T")[0],
              sessionNumber: "[לא צוין]",
              openingRemarks: "",
              topicsDiscussed: [{ topic: "נושא עיקרי", summary: rawSummary }],
              decisions: [],
              nextSteps: [],
              concludingNotes: ""
            },
            analyzedAt: new Date().toISOString()
          }
        });
      } catch (aiErr: any) {
        console.warn("AI generation failed or unavailable, using deterministic local analysis fallback:", aiErr?.message || aiErr);

        const hasVoting = /הצבעה|הצביעו|בעד|נגד|נמנע|تصويت|صوت|مع|ضد|امتناع/i.test(rawSummary);
        const hasSpecificNumbers = /\d+\s*(בעד|נגד|נמנעים|קולות|صوت|أصوات)/i.test(rawSummary);
        const hasDecisions = /הוחלט|סוכם|אושר|החלטה|تقرر|تم الاتفاق|تمت الموافقة|قرار/i.test(rawSummary);

        const detectedIssues: any[] = [];
        const detectedSuggestions: any[] = [];
        const detectedClarifications: string[] = [];

        if (hasVoting && !hasSpecificNumbers) {
          detectedIssues.push({
            id: "fallback-issue-1",
            type: "vote_without_result",
            title: isHebrew ? "אזכור הצבעה ללא תוצאה מספרית מפורטת" : "ذكر تصويت دون نتائج رقمية محددة",
            description: isHebrew
              ? "הטקסט מזכיר קיום הצבעה, אך לא מפרט את מניין הקולות המדויק (בעד, נגד, נמנעים)."
              : "يذكر النص إجراء تصويت، لكنه لا يفصل عدد الأصوات الدقيق (مع، ضد، ممتنع).",
            suggestion: isHebrew
              ? "יש להוסיף את תוצאות ההצבעה המלאות כפי שנרשמו בישיבה."
              : "يرجى إضافة نتائج التصويت الكاملة كما سُجلت في الجلسة.",
            severity: "high"
          });
          detectedClarifications.push(
            isHebrew
              ? "מה היו תוצאות ההצבעה המדויקות (כמה בעד, כמה נגד, כמה נמנעו)?"
              : "ما هي النتائج الدقيقة للتصويت (كم مع، كم ضد، كم ممتنع)؟"
          );
        }

        if (!/נוכח|משתתפ|נכחו|حضور|مشارك|أعضاء/i.test(rawSummary)) {
          detectedIssues.push({
            id: "fallback-issue-2",
            type: "missing_info",
            title: isHebrew ? "חסרה רשימת נוכחים מפורטת" : "قائمة الحاضرين غير مفصلة",
            description: isHebrew
              ? "הסיכום אינו כולל שמות של חברי המועצה שנכחו בישיבה."
              : "الملخص لا يتضمن أسماء أعضاء المجلس الذين حضروا الجلسة.",
            suggestion: isHebrew
              ? "מומלץ להוסיף רשימת משתתפים ובעלי תפקידים שנכחו."
              : "يوصى بإضافة قائمة المشاركين وأصحاب المناصب الذين حضروا.",
            severity: "medium"
          });
          detectedClarifications.push(
            isHebrew
              ? "אילו חברי מועצה ובעלי תפקידים נכחו בדיון?"
              : "من هم أعضاء المجلس وأصحاب المناصب الذين حضروا النقاش؟"
          );
        }

        if (!hasDecisions) {
          detectedSuggestions.push({
            id: "fallback-sug-1",
            category: "structure",
            text: isHebrew
              ? "מומלץ להוסיף סעיף מוגדר של ״החלטות שהתקבלו״ כדי להבטיח בהירות לפרוטוקול הרשמי."
              : "يوصى بإضافة بند محدد لـ 'القرارات المتخذة' لضمان الوضوح في المحضر الرسمي."
          });
        }

        const paragraphs = rawSummary.split(/\n\s*\n/).filter((p) => p.trim());
        const topics = paragraphs.map((p, idx) => ({
          topic: isHebrew ? `נושא ${idx + 1}` : `موضوع ${idx + 1}`,
          summary: p.trim()
        }));

        return res.json({
          success: true,
          isFallback: true,
          data: {
            improvedSummary: rawSummary.trim(),
            grammarAndClarityNotes: [
              isHebrew
                ? "בוצעה סריקה מבנית ולוגית מקיפה של הטקסט."
                : "تم إجراء فحص هيكلي ومنطقي شامل للنص."
            ],
            consistencyIssues: detectedIssues,
            suggestions: detectedSuggestions,
            clarificationQuestions: detectedClarifications,
            protocolDraft: {
              meetingTitle: meetingTitle || (isHebrew ? "פרוטוקול ישיבת מליאה" : "محضر الجلسة العامة"),
              meetingDate: meetingDate || new Date().toISOString().split("T")[0],
              sessionNumber: "[לא צוין]",
              openingRemarks: isHebrew ? "נפתחה ישיבת המליאה." : "افتتحت الجلسة العامة.",
              topicsDiscussed: topics.length > 0 ? topics : [{ topic: isHebrew ? "סדר יום" : "جدول الأعمال", summary: rawSummary }],
              decisions: [],
              nextSteps: [],
              concludingNotes: ""
            },
            analyzedAt: new Date().toISOString()
          }
        });
      }
    } catch (err: any) {
      console.error("Error in /api/secretary-agent/analyze:", err);
      return res.status(500).json({
        error: err.message || "שגיאה פנימית בעיבוד הסיכום"
      });
    }
  });

  // In-memory / server persistent cache for automatic 7-day attendance reminder notifications
  const generatedReminders: Array<{
    id: string;
    meetingId: string;
    title: string;
    message: string;
    date: string;
    read: boolean;
    type: "attendance";
  }> = [];

  const checkAndTrigger7DayReminders = async () => {
    try {
      const dumpPath = path.join(process.cwd(), "src/data/supabase_migration_dump.json");
      if (!fs.existsSync(dumpPath)) return;
      const dump = JSON.parse(fs.readFileSync(dumpPath, "utf8"));
      const meetings = dump.meetings || [];

      const now = Date.now();
      const SEVEN_DAYS_MS = 7 * 24 * 60 * 60 * 1000;

      for (const m of meetings) {
        if (!m.meeting_date) continue;
        const dateStr = String(m.meeting_date).split("T")[0];
        const parts = dateStr.split("-");
        if (parts.length < 3) continue;

        const meetingStart = new Date(
          parseInt(parts[0], 10),
          parseInt(parts[1], 10) - 1,
          parseInt(parts[2], 10),
          18,
          0,
          0
        ).getTime();
        const rsvpOpenTime = meetingStart - SEVEN_DAYS_MS;

        if (now >= rsvpOpenTime && now <= meetingStart) {
          const reminderId = `reminder-7day-${m.id}`;
          const existing = generatedReminders.find((r) => r.id === reminderId);
          if (!existing) {
            generatedReminders.unshift({
              id: reminderId,
              meetingId: String(m.id),
              title: `תזכורת: אישור הגעה נפתח לישיבה ${m.title}`,
              message: `הישיבה תתקיים בתאריך ${dateStr}. טופס אישור ההגעה פתוח כעת למענה (בחלון 7 הימים).`,
              date: new Date(rsvpOpenTime).toISOString(),
              read: false,
              type: "attendance"
            });
          }
        }
      }
    } catch (schedErr) {
      console.warn("Error running autonomous 7-day reminder check:", schedErr);
    }
  };

  setTimeout(() => {
    checkAndTrigger7DayReminders();
  }, 3000);
  setInterval(() => {
    checkAndTrigger7DayReminders();
  }, 30 * 60 * 1000);

  app.get("/api/notifications/reminders", async (req, res) => {
    await checkAndTrigger7DayReminders();
    return res.json({ reminders: generatedReminders });
  });

  // Vite middleware for development
  if (process.env.NODE_ENV !== "production") {
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: "spa"
    });
    app.use(vite.middlewares);
  } else {
    const distPath = path.join(process.cwd(), "dist");
    app.use(express.static(distPath));
    app.get("*", (req, res) => {
      res.sendFile(path.join(distPath, "index.html"));
    });
  }

  app.listen(PORT, "0.0.0.0", () => {
    console.log(`Server running on http://localhost:${PORT}`);
  });
}

startServer().catch((err) => {
  console.error("Fatal error starting server:", err);
});
