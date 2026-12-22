package io.github.ibexwaves.birrmeter

/**
 * Where the app sends people. The app itself never connects to these: it opens them in the browser.
 */
object AppLinks {
    const val REPO = "https://github.com/ibexwaves/birrmeter-android"
    const val SITE = "https://ibexwaves.github.io/birrmeter"

    /**
     * The public telebirr receipt page for a transaction
     * number. It works for received and sent payments.
     */
    fun receipt(txId: String) = "https://transactioninfo.ethiotelecom.et/receipt/${android.net.Uri.encode(txId)}"
}
