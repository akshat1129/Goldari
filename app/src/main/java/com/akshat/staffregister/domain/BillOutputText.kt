package com.akshat.staffregister.domain

/** How a print went. A failed print never touches the saved bill (scope 10.1). */
enum class PrintResult {
    /** No printer chosen in Settings. */
    NOT_SET_UP,
    PRINTED,
    /** Android 12+: the "Nearby devices" permission is off. */
    NO_PERMISSION,
    BLUETOOTH_OFF,
    /** Printer off, out of paper, out of range, or no longer paired. */
    FAILED
}

/** How saving the bill's image to the gallery went (scope 10.3). */
enum class ImageResult {
    /** Saving bill images is turned off in Settings. */
    OFF,
    SAVED,
    /** Android 8 and 9: the storage permission is off. */
    NO_PERMISSION,
    FAILED
}

/** One message after a bill is made, printed or saved, and the action it offers. */
data class OutputMessage(val text: String, val action: OutputAction?)

enum class OutputAction { VIEW, RETRY_PRINT }

object BillOutputText {
    /** Why a print did not happen, to follow "did not print: ". */
    private fun reason(print: PrintResult): String? = when (print) {
        PrintResult.NOT_SET_UP, PrintResult.PRINTED -> null
        PrintResult.NO_PERMISSION -> "allow Nearby devices in Settings, Printer."
        PrintResult.BLUETOOTH_OFF -> "Bluetooth is off."
        PrintResult.FAILED -> "check the printer is on, has paper and is near."
    }

    private fun printProblem(print: PrintResult): String? = reason(print)?.let { "It did not print: $it" }

    private fun imageProblem(image: ImageResult): String? = when (image) {
        ImageResult.OFF, ImageResult.SAVED -> null
        ImageResult.NO_PERMISSION -> "The image was not saved: allow storage in Settings, Bill images."
        ImageResult.FAILED -> "The image could not be saved in the gallery."
    }

    /** After Generate bill: the bill is always saved by now; printing and the image may not have worked. */
    fun afterGenerate(number: Int, print: PrintResult, image: ImageResult): OutputMessage {
        val head = if (print == PrintResult.PRINTED) "Bill #$number saved and printed." else "Bill #$number saved."
        val problems = listOfNotNull(printProblem(print), imageProblem(image))
        val action = if (printProblem(print) != null) OutputAction.RETRY_PRINT else OutputAction.VIEW
        return OutputMessage((listOf(head) + problems).joinToString(" "), action)
    }

    /** After an edit is saved (scope 9.5). The image may not have been redrawn. */
    fun afterEdit(number: Int, image: ImageResult): String =
        (listOf("Bill #$number changed.") + listOfNotNull(imageProblem(image))).joinToString(" ")

    /** After Reprint or Retry. */
    fun afterPrint(number: Int, print: PrintResult): OutputMessage = when (print) {
        PrintResult.PRINTED -> OutputMessage("Bill #$number printed.", null)
        PrintResult.NOT_SET_UP -> OutputMessage("No printer is chosen yet. Choose one in Settings, Printer.", null)
        else -> OutputMessage("Bill #$number did not print: " + reason(print), OutputAction.RETRY_PRINT)
    }

    /** After Save image again. */
    fun afterSave(number: Int, image: ImageResult, place: String): String = when (image) {
        ImageResult.SAVED, ImageResult.OFF -> "Bill #$number image saved in $place"
        ImageResult.NO_PERMISSION, ImageResult.FAILED -> imageProblem(image)!!
    }

    /** Under Test print in Settings. */
    fun testPrint(print: PrintResult): String = when (print) {
        PrintResult.PRINTED -> "Sent to the printer. Check the paper."
        PrintResult.NOT_SET_UP -> "Choose a printer first."
        else -> "Did not print: " + reason(print)
    }
}
