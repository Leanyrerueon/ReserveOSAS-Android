package com.ucc.reserveosas.session

/**
 * The website's password rules (AuthController::PASSWORD_RULES), checked on the phone too so the
 * checklist updates while typing. The server checks again; if the rules there change, update these.
 */
object PasswordRules {
    const val MAX_LENGTH = 72   // bcrypt ignores anything past 72 bytes.

    data class Rule(val label: String, val test: (String) -> Boolean)

    val rules = listOf(
        Rule("At least 8 characters") { it.length in 8..MAX_LENGTH },
        Rule("An uppercase letter (A-Z)") { p -> p.any { it in 'A'..'Z' } },
        Rule("A lowercase letter (a-z)") { p -> p.any { it in 'a'..'z' } },
        Rule("A number (0-9)") { p -> p.any { it in '0'..'9' } },
        Rule("A special character (e.g. ! @ # \$ %)") { p ->
            p.any { !(it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it.isWhitespace()) }
        },
    )

    /** Same wording as the website: "Password needs: an uppercase letter (A-Z), a number (0-9)." */
    fun error(password: String): String? {
        if (password.toByteArray(Charsets.UTF_8).size > MAX_LENGTH) {
            return "Password must be $MAX_LENGTH characters or fewer."
        }
        val missing = rules.filterNot { it.test(password) }
            .map { r -> r.label.replaceFirstChar { it.lowercase() } }
        return if (missing.isEmpty()) null else "Password needs: ${missing.joinToString(", ")}."
    }
}
