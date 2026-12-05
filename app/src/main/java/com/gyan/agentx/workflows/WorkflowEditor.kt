package com.gyan.agentx.workflows

import com.gyan.agentx.domain.model.NodeType
import com.gyan.agentx.domain.model.WorkflowNode
import java.util.UUID

/**
 * In-memory workflow canvas state for Phase 1.
 * Nodes can be added, removed and reordered for real; execution lands in Phase 6,
 * so nothing here claims a workflow ran.
 */
class WorkflowEditor {
    private val _nodes = kotlinx.coroutines.flow.MutableStateFlow<List<WorkflowNode>>(emptyList())
    val nodes: kotlinx.coroutines.flow.StateFlow<List<WorkflowNode>> = _nodes

    fun addNode(type: NodeType) {
        val node = WorkflowNode(
            id = UUID.randomUUID().toString(),
            type = type,
            label = "${type.displayName} step ${_nodes.value.size + 1}"
        )
        _nodes.value = _nodes.value + node
    }

    fun removeNode(id: String) {
        _nodes.value = _nodes.value.filter { it.id != id }
    }

    fun moveUp(id: String) {
        val list = _nodes.value.toMutableList()
        val index = list.indexOfFirst { it.id == id }
        if (index > 0) {
            val node = list.removeAt(index)
            list.add(index - 1, node)
            _nodes.value = list
        }
    }

    fun moveDown(id: String) {
        val list = _nodes.value.toMutableList()
        val index = list.indexOfFirst { it.id == id }
        if (index >= 0 && index < list.size - 1) {
            val node = list.removeAt(index)
            list.add(index + 1, node)
            _nodes.value = list
        }
    }

    fun clear() {
        _nodes.value = emptyList()
    }
}
