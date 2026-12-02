package com.example.foodhub_app.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import org.json.JSONObject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class FoodHubSession(context: Context) {

    val sharedPres: SharedPreferences =context.getSharedPreferences("FoodHub", Context.MODE_PRIVATE)

    // Emits whenever the session ends (user tapped logout, JWT expired, or server returned 401).
    // The activity listens to this and sends the user back to the auth screen.
    private val _logoutEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val logoutEvents: SharedFlow<Unit> = _logoutEvents.asSharedFlow()

    fun storeToken(token:String){
        sharedPres.edit().putString("token",token).apply()
    }
    fun getToken():String?{
        sharedPres.getString("token",null)?.let{
            return it
        }
        return null
    }

    fun storeRestaurantId(restaurantId:String){
        sharedPres.edit().putString("restaurantId",restaurantId).apply()
    }
    fun getRestaurantId():String?{
        sharedPres.getString("restaurantId",null)?.let{
            return it
        }
        return null
    }

    /** Expiry time of the stored JWT in epoch millis, or null if there is no token or no `exp` claim. */
    fun getTokenExpiryMillis(): Long? {
        val token = getToken() ?: return null
        return try {
            val payload = token.split(".").getOrNull(1) ?: return null
            val json = String(Base64.decode(payload, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP))
            val exp = JSONObject(json).optLong("exp", 0L)
            if (exp > 0) exp * 1000 else null
        } catch (e: Exception) {
            null
        }
    }

    /** True when a token is stored and its `exp` claim is in the past. */
    fun isTokenExpired(): Boolean {
        val expiry = getTokenExpiryMillis() ?: return false
        return System.currentTimeMillis() >= expiry
    }

    /** True when there is a token that has not expired yet. */
    fun isLoggedIn(): Boolean = getToken() != null && !isTokenExpired()

    fun logout() {
        val hadToken = getToken() != null
        sharedPres.edit().remove("token").remove("restaurantId").apply()
        if (hadToken) _logoutEvents.tryEmit(Unit)
    }
}
