package com.example.foodhub_app.ui.feature.home

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.foodhub_app.data.FoodApi
import com.example.foodhub_app.data.FoodHubSession
import com.example.foodhub_app.data.model.Restaurants
import com.example.foodhub_app.data.remote.ApiResponse
import com.example.foodhub_app.data.remote.safeApiCall
import com.stripe.android.core.injection.InjectorKey
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeScreenViewModel @Inject constructor(private val foodApi: FoodApi,val session: FoodHubSession): ViewModel() {

    private val _uiState= MutableStateFlow<states>(states.loading)
    val uiState=_uiState.asStateFlow()

    init{
        getProfile()
    }
    fun getProfile(){
        _uiState.value= states.loading
        viewModelScope.launch{
            val res= safeApiCall {
                foodApi.getRestaurantProfile()
            }

            when(res){
                is ApiResponse.Success->{
                    _uiState.value=states.success(res.data)
                    Log.d("RestuarantId", res.data.id)
                    session.storeRestaurantId(res.data.id)
                }

                else->{
                    _uiState.value=states.error
                }
            }
        }
    }
    // Clears the token; MainActivity's SessionWatcher then navigates to the auth screen
    fun logout() {
        session.logout()
    }

    sealed class states{
        object loading:states()
        object error:states()
        data class success(val data: Restaurants):states()
    }
}