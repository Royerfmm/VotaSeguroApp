package com.votaseguro.mobile.core.validation

/**
 * Ecuadorian national id (cedula): 10 digits, province 01-24 or 30, third digit below 6 and a
 * modulus 10 check digit with coefficients 2,1,2,1,...
 */
object NationalIdValidator {

    fun isValid(value: String?): Boolean {
        if (value == null || value.length != 10 || !value.all { it.isDigit() }) {
            return false
        }
        val province = value.substring(0, 2).toInt()
        if (province !in 1..24 && province != 30) {
            return false
        }
        if (value[2].digitToInt() >= 6) {
            return false
        }
        val sum = (0 until 9).sumOf { index ->
            val product = value[index].digitToInt() * if (index % 2 == 0) 2 else 1
            if (product > 9) product - 9 else product
        }
        val checkDigit = (10 - sum % 10) % 10
        return checkDigit == value[9].digitToInt()
    }
}
