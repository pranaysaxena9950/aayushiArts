package com.aayushiarts.data

/** A logged-in customer. [phone] is the 10-digit number without +91. */
data class User(val uid: String, val phone: String)

data class Address(
    val label: String,
    val line: String,
    val city: String,
    val pin: String,
    val state: String,
) {
    val oneLine get() = "$line, $city, $state $pin"
}

data class Profile(val name: String = "", val addresses: List<Address> = emptyList()) {
    companion object {
        const val MAX_ADDRESSES = 10
    }
}

const val COUNTRY_CODE = "+91"

/** How a 10-digit number is shown to people, e.g. "+91 9876543210". */
fun showPhone(phone: String) = "$COUNTRY_CODE $phone"

object Validation {
    /** Keeps the 10 digits of a typed or pasted number, e.g. "+91 98765 43210" or "098765 43210". */
    fun cleanPhone(typed: String): String {
        val digits = typed.filter { it in '0'..'9' }
        // Without a plus, 91 is only a country code when 10 more digits follow: 91xxxxxxxx is a real number.
        val hasCode = typed.trimStart().startsWith(COUNTRY_CODE) || (digits.length == 12 && digits.startsWith("91"))
        return (if (hasCode) digits.drop(2) else digits).trimStart('0').take(10)
    }

    fun phone(value: String) = Regex("[6-9]\\d{9}").matches(value)
    /** The same check is in firestore.rules. */
    fun email(value: String) =
        value.length <= 100 && Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+([.][A-Za-z0-9-]+)+").matches(value)
    fun pinCode(value: String) = Regex("[1-9]\\d{5}").matches(value)
}
