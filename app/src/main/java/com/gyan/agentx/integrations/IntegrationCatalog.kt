package com.gyan.agentx.integrations

import com.gyan.agentx.domain.model.Integration

/**
 * Integration catalog. Toggles are persisted in DataStore in Phase 1;
 * Supabase is live since Phase 8; the other connection flows land in
 * later phases.
 */
object IntegrationCatalog {

    val integrations: List<Integration> = listOf(
        Integration(
            id = "supabase",
            name = "Supabase",
            description = "Auth, Postgres and Edge Functions for cloud sync.",
            category = "Backend",
            connectPhase = "Live now"
        ),
        Integration(
            id = "google_drive",
            name = "Google Drive",
            description = "Read documents from Drive into the Knowledge Base.",
            category = "Storage",
            connectPhase = "Later phase"
        ),
        Integration(
            id = "slack",
            name = "Slack",
            description = "Send agent results to a Slack channel.",
            category = "Messaging",
            connectPhase = "Later phase"
        ),
        Integration(
            id = "github",
            name = "GitHub",
            description = "Let agents read repos and open pull requests.",
            category = "Developer",
            connectPhase = "Later phase"
        ),
        Integration(
            id = "notion",
            name = "Notion",
            description = "Use Notion pages as agent knowledge.",
            category = "Productivity",
            connectPhase = "Later phase"
        ),
        Integration(
            id = "zapier",
            name = "Zapier",
            description = "Trigger thousands of apps from agent tasks.",
            category = "Automation",
            connectPhase = "Later phase"
        )
    )
}
