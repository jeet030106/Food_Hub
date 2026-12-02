package com.example.foodhub_app.ui.feature.home

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.foodhub_app.data.FoodApi
import com.example.foodhub_app.data.FoodHubSession
import com.example.foodhub_app.data.model.Category
import com.example.foodhub_app.data.model.Restaurants
import com.example.foodhub_app.data.remote.ApiResponse
import com.example.foodhub_app.data.remote.safeApiCall
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeScreenViewModel@Inject constructor(
    private val foodApi: FoodApi,
    private val session: FoodHubSession
): ViewModel() {

    private val _uiState = MutableStateFlow<HomeScreenState>(HomeScreenState.Loading)
    val uiState=_uiState.asStateFlow()

    private val _navigationEvent=MutableSharedFlow<HomeScreenNavigationEvents?>()
    val navigationEvent=_navigationEvent.asSharedFlow()
    var categories=emptyList<Category>()
    var restaurants=emptyList<Restaurants>()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    // Restaurants after applying the search query; equals the full list when the query is blank
    private val _filteredRestaurants = MutableStateFlow<List<Restaurants>>(emptyList())
    val filteredRestaurants = _filteredRestaurants.asStateFlow()
    init {
        viewModelScope.launch {
            getCategory()
            getPopularRestaurants()
            if(categories.isNotEmpty() && restaurants.isNotEmpty()){
                _uiState.value=HomeScreenState.Success
            }else{
                _uiState.value=HomeScreenState.Empty
            }
        }
    }

    private suspend fun getCategory(){
            val response= safeApiCall {
                foodApi.getCategories()

            }
        Log.d("JeetC",response.toString())
            when(response){
                is ApiResponse.Success->{
                    categories=response.data.data
                    Log.d("Jeet",categories.toString())
                }

                else -> {
                }
            }

    }

    private suspend fun getPopularRestaurants(){
        val response= safeApiCall {
            foodApi.getRestaurants(40.7128,-74.0060)
        }
        when(response){
            is ApiResponse.Success->{
                restaurants=response.data.data
               Log.d("Jeet",restaurants.toString())
                applySearchFilter()
            }
            else -> {
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        applySearchFilter()
    }

    // Matches the query against restaurant name, address and category name (case-insensitive)
    private fun applySearchFilter() {
        val query = _searchQuery.value.trim()
        if (query.isEmpty()) {
            _filteredRestaurants.value = restaurants
            return
        }
        val matchingCategoryIds = categories
            .filter { it.name.contains(query, ignoreCase = true) }
            .map { it.id }
            .toSet()
        _filteredRestaurants.value = restaurants.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.address.contains(query, ignoreCase = true) ||
                it.categoryId in matchingCategoryIds
        }
    }

    // Clears the token; MainActivity's SessionWatcher then navigates to the auth screen
    fun logout() {
        session.logout()
    }

    fun onRestaurantSelected(it: Restaurants){
        viewModelScope.launch {
            _navigationEvent.emit(
                HomeScreenNavigationEvents.NavigateToDetail(
                    it.name,
                    it.imageUrl,
                    it.id
                )
            )
        }
    }
    sealed class HomeScreenState{
        object Empty :HomeScreenState()
        object Loading:HomeScreenState()
        object Success:HomeScreenState()
    }

    sealed class HomeScreenNavigationEvents{
        data class NavigateToDetail(val name:String,val imageUrl:String,val restaurantId:String):HomeScreenNavigationEvents()
    }
}