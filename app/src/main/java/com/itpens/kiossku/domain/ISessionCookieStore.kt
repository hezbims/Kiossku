package com.itpens.kiossku.domain

/**
 * The part of the session responsible for clearing persistent cookies.
 * Called by [SessionManager.onLoggedOut] so old session cookies are not
 * carried into the next guest/login mode.
 */
interface ISessionCookieStore {
    fun clearCookies()
}
