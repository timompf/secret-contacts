package de.timompf.secretcontacts.core.dav

class DavException(val kind: Kind, message: String, cause: Throwable? = null) : Exception(message, cause) {
    enum class Kind { UNAUTHORIZED, NOT_FOUND, NETWORK, PRECONDITION_FAILED, INVALID_SYNC_TOKEN, SERVER }
}
