package com.gyan.agentx.integrations.supabase

import com.gyan.agentx.domain.model.Agent
import com.gyan.agentx.domain.model.AgentRole

/**
 * Pure agent-sync merge logic (Phase 8). No network, no Android — unit tested.
 *
 * Rule: agents are matched by id; the newer `updatedAt` wins. Local-only
 * agents upload, remote-only agents download, and a newer remote version
 * replaces the local copy (and vice versa). Sync is additive: it never
 * deletes an agent on either side.
 */
object SupabaseSync {

    /** What one sync run has to do. */
    data class SyncPlan(
        /** Local agents to send to Supabase (new locally, or newer locally). */
        val toUpload: List<Agent>,
        /** Remote agents to write into the local Room database. */
        val toApplyLocally: List<Agent>
    )

    fun planSync(local: List<Agent>, remote: List<Agent>): SyncPlan {
        val remoteById = remote.associateBy { it.id }
        val localById = local.associateBy { it.id }
        val toUpload = mutableListOf<Agent>()
        val toApplyLocally = mutableListOf<Agent>()
        for (agent in local) {
            val match = remoteById[agent.id]
            when {
                match == null -> toUpload.add(agent)
                agent.updatedAt > match.updatedAt -> toUpload.add(agent)
                match.updatedAt > agent.updatedAt -> toApplyLocally.add(match)
                else -> Unit // identical timestamps — already in sync
            }
        }
        for (agent in remote) {
            if (agent.id !in localById) toApplyLocally.add(agent)
        }
        return SyncPlan(toUpload = toUpload, toApplyLocally = toApplyLocally)
    }

    /** Result of one completed sync run — real counts only. */
    data class SyncResult(
        val uploaded: Int,
        val downloaded: Int,
        val updatedLocal: Int,
        val updatedRemote: Int,
        /** Epoch millis of this sync, for the "Last synced" line. */
        val syncedAtMillis: Long
    ) {
        val totalChanged: Int get() = uploaded + downloaded + updatedLocal + updatedRemote
    }

    fun Agent.toRow(ownerId: String): SupabaseAgentRow = SupabaseAgentRow(
        id = id,
        ownerId = ownerId,
        name = name,
        role = role.name,
        instructions = instructions,
        modelId = modelId,
        toolPermissions = tools,
        knowledgeAccess = knowledgeAccess,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    fun SupabaseAgentRow.toAgent(): Agent = Agent(
        id = id,
        name = name,
        role = runCatching { AgentRole.valueOf(role) }.getOrDefault(AgentRole.CUSTOM),
        instructions = instructions,
        modelId = modelId,
        tools = (toolPermissions ?: emptyList()).sorted(),
        knowledgeAccess = knowledgeAccess ?: emptyList(),
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

/**
 * The one-time setup SQL the user runs in their Supabase project's SQL
 * Editor. The app cannot create the table or the policy itself — this text
 * is shown in Integrations with a Copy button. Row Level Security keeps
 * every user to their own rows: `owner_id` must equal `auth.uid()`.
 */
object SupabaseSetupSql {
    const val SQL = """-- AGENT X — run once in your Supabase project's SQL Editor.
-- Creates the agents table and turns on Row Level Security so each
-- signed-in user can only read and write their own agents.
-- The app cannot create this table for you; run this SQL yourself.

create table if not exists public.agents (
  id text primary key,
  owner_id uuid not null,
  name text not null,
  role text not null,
  instructions text not null,
  model_id text not null,
  tool_permissions jsonb not null default '[]'::jsonb,
  knowledge_access jsonb not null default '[]'::jsonb,
  created_at bigint not null,
  updated_at bigint not null
);

alter table public.agents enable row level security;

drop policy if exists "Users manage their own agents" on public.agents;

create policy "Users manage their own agents"
  on public.agents
  for all
  using (auth.uid() = owner_id)
  with check (auth.uid() = owner_id);
"""
}
