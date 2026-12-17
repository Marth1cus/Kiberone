package com.kiberzapis.server.db

import org.jetbrains.exposed.sql.Column
import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.statements.InsertStatement

@Suppress("UNCHECKED_CAST")
fun <T : Table> T.insertAndGetId(body: T.(InsertStatement<Number>) -> Unit): Long {
    val statement = insert(body)
    val id = columns.single { it.name == "id" } as Column<Long>
    return statement[id]
}
