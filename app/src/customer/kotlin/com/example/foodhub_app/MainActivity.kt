package com.example.foodhub_app

import android.animation.ObjectAnimator
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.animation.OvershootInterpolator
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.core.animation.doOnEnd
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.foodhub_app.data.FoodApi
import com.example.foodhub_app.data.FoodHubSession
import com.example.foodhub_app.data.model.FoodItem
import com.example.foodhub_app.ui.feature.add_address.AddAddressScreen
import com.example.foodhub_app.ui.feature.address_list.AddressListScreen
import com.example.foodhub_app.ui.feature.auth.AuthScreen
import com.example.foodhub_app.ui.feature.auth.login.SignInScreen
import com.example.foodhub_app.ui.feature.auth.signup.SignUpScreen
import com.example.foodhub_app.ui.feature.cart.CartScreen
import com.example.foodhub_app.ui.feature.cart.CartScreenViewModel
import com.example.foodhub_app.ui.feature.food_item_details.FoodDetailsScreen
import com.example.foodhub_app.ui.feature.home.HomeScreen
import com.example.foodhub_app.ui.feature.order_details.OrderDetailScreen
import com.example.foodhub_app.ui.feature.order_success.OrderSuccessScreen
import com.example.foodhub_app.ui.feature.orders.OrderListScreen
import com.example.foodhub_app.ui.feature.restaurant_details.RestaurantDetailScreen
import com.example.foodhub_app.ui.navigation.AddAddress
import com.example.foodhub_app.ui.navigation.AddressList
import com.example.foodhub_app.ui.navigation.Auth
import com.example.foodhub_app.ui.navigation.Cart
import com.example.foodhub_app.ui.navigation.FoodDetails
import com.example.foodhub_app.ui.navigation.Home
import com.example.foodhub_app.ui.navigation.Login
import com.example.foodhub_app.ui.navigation.Notification
import com.example.foodhub_app.ui.navigation.OrderDetail
import com.example.foodhub_app.ui.navigation.OrderList
import com.example.foodhub_app.ui.navigation.OrderSuccess
import com.example.foodhub_app.ui.navigation.RestaurantDetail
import com.example.foodhub_app.ui.navigation.SessionWatcher
import com.example.foodhub_app.ui.navigation.SignUp
import com.example.foodhub_app.ui.navigation.foodItemNavType
import com.example.foodhub_app.ui.navigation.navRoutes
import com.example.foodhub_app.ui.theme.CustomNavHost
import com.example.foodhub_app.ui.theme.FoodHubBottomBar
import com.example.foodhub_app.ui.theme.FoodHubBottomBarItem
import com.example.foodhub_app.ui.theme.FoodHub_AppTheme
import com.google.firebase.messaging.FirebaseMessaging
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import kotlin.reflect.typeOf

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    var splashScreen=true
    @Inject
    lateinit var foodApi: FoodApi
    @Inject
    lateinit var session: FoodHubSession

    sealed class BottomNavItems(val routes: navRoutes,val icon:Int,val label:String){
        object Home:BottomNavItems(com.example.foodhub_app.ui.navigation.Home,R.drawable.ic_home,"Home")
        object Cart:BottomNavItems(com.example.foodhub_app.ui.navigation.Cart,R.drawable.ic_cart,"Cart")
        object Notification:BottomNavItems(com.example.foodhub_app.ui.navigation.Notification,R.drawable.ic_notification,"Alerts")
        object OrderList:BottomNavItems(com.example.foodhub_app.ui.navigation.OrderList,R.drawable.ic_nav_orders,"Orders")
    }


    @OptIn(ExperimentalSharedTransitionApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        lifecycleScope.launchWhenStarted {
            try {
                val token = FirebaseMessaging.getInstance().token.await() // using kotlinx-coroutines-play-services or similar helper
                Log.d("FCM_TEST", "Token: $token")
            } catch (e: Exception) {
                Log.w("FCM_TEST", "Token fetch failed", e)
            }
        }
        installSplashScreen().apply {
            setKeepOnScreenCondition { splashScreen }
            setOnExitAnimationListener { splashScreenView ->
                val zoomX = ObjectAnimator.ofFloat(splashScreenView.iconView, View.SCALE_X, 1f, 0f)
                val zoomY = ObjectAnimator.ofFloat(splashScreenView.iconView, View.SCALE_Y, 1f, 0f)
                zoomX.duration = 500
                zoomY.duration = 500
                zoomX.interpolator = OvershootInterpolator()
                zoomY.interpolator = OvershootInterpolator()
                zoomX.doOnEnd { splashScreenView.remove() }
                zoomY.doOnEnd { splashScreenView.remove() }
                zoomX.start()
                zoomY.start()
            }
        }

        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // An expired JWT counts as logged out: clear it and start on the auth screen
        if (session.isTokenExpired()) session.logout()
        val startDestination: navRoutes = if (session.getToken() == null) Auth else Home
        setContent {
            FoodHub_AppTheme {
                val showBottomBar=remember{
                    mutableStateOf(false)
                }
                val  navItems=listOf(BottomNavItems.Home,BottomNavItems.Cart,BottomNavItems.Notification,BottomNavItems.OrderList)
                val cartViewModel: CartScreenViewModel= hiltViewModel()
                val navController = rememberNavController()
                val itemCount=cartViewModel.itemCount.collectAsStateWithLifecycle()
                Scaffold(modifier = Modifier.fillMaxSize(),

                    bottomBar ={
                        val currentRoute=navController.currentBackStackEntryAsState().value?.destination
                        AnimatedVisibility(visible = showBottomBar.value) {
                            FoodHubBottomBar {
                                navItems.forEach { item ->
                                    val selected=currentRoute?.hierarchy?.any { it.route==item.routes::class.qualifiedName }==true
                                    FoodHubBottomBarItem(
                                        icon = item.icon,
                                        label = item.label,
                                        selected = selected,
                                        onClick = { navController.navigate(item.routes) },
                                        badgeCount = if (item.routes == Cart) itemCount.value else 0
                                    )
                                }
                            }
                        }

                    }
                ) { innerPadding ->



                    SessionWatcher(session, navController)

                    SharedTransitionLayout {
                        CustomNavHost(
                            // The padding is now applied directly here
                            modifier = Modifier.padding(innerPadding),
                            navController = navController,
                            startDestination = startDestination
                        ) {
                            composable<SignUp> {
                                showBottomBar.value=false
                                SignUpScreen(navController)
                            }
                            composable<Auth> {
                                showBottomBar.value=false
                                AuthScreen(navController)
                            }
                            composable<Login> {
                                showBottomBar.value=false
                                SignInScreen(navController)
                            }
                            composable<Home> {
                                showBottomBar.value=true
                                HomeScreen(
                                    navController,
                                    this
                                )
                            }
                            composable<RestaurantDetail> {
                                showBottomBar.value=false
                                val route = it.toRoute<RestaurantDetail>()
                                RestaurantDetailScreen(
                                    navController, route.name, route.imageUrl, route.restaurantId,
                                    this
                                )
                            }
                            composable<FoodDetails>(
                                typeMap = mapOf(
                                    typeOf<FoodItem>() to foodItemNavType
                                )
                            ) {
                                showBottomBar.value=false
                                val route = it.toRoute<FoodDetails>()
                                FoodDetailsScreen(navController, this, route.foodItem)
                            }
                            composable<Cart> {
                                showBottomBar.value=true
                                cartViewModel.getCart()
                                CartScreen(navController,cartViewModel)
                            }
                            composable<Notification>{
                                showBottomBar.value=true
                            }
                            composable<AddressList>{
                                showBottomBar.value=false
                                val selectedAddress = cartViewModel.selectedAddress.collectAsStateWithLifecycle()
                                AddressListScreen(
                                    navController = navController,
                                    selectedAddressId = selectedAddress.value?.id,
                                    onAddressSelected = { address ->
                                        cartViewModel.setSelectedAddress(address)
                                        // Popping to Cart explicitly keeps a double tap from popping twice
                                        navController.popBackStack(Cart, inclusive = false)
                                    }
                                )
                            }
                            composable<AddAddress>{
                                showBottomBar.value=false
                                AddAddressScreen(navController)
                            }
                            composable<OrderSuccess>{
                                showBottomBar.value=false
                                val orderId=it.toRoute<OrderSuccess>().orderId
                                OrderSuccessScreen(navController = navController, orderId = orderId)

                            }
                            composable<OrderList>{
                                showBottomBar.value=true
                                OrderListScreen(navController)
                            }
                            composable<OrderDetail>{
                                showBottomBar.value=true
                                val route=it.toRoute<OrderDetail>()
                                OrderDetailScreen(navController,route.orderId)
                            }
                        }
                    }
                }
            }
        }
        if(::foodApi.isInitialized){
            Log.d("Jeet","Initialized")
        }
        CoroutineScope(Dispatchers.IO).launch {
            delay(3000)
            splashScreen=false
        }
    }
}