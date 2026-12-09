package com.example.pw1_tv_32_tymoshchenko.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.example.pw1_tv_32_tymoshchenko.model.MicrogridSiteItem
import com.example.pw1_tv_32_tymoshchenko.ui.components.MenuButton
import com.example.pw1_tv_32_tymoshchenko.ui.components.ScreenTitle
import com.example.pw1_tv_32_tymoshchenko.ui.navigation.Screen
import com.example.pw1_tv_32_tymoshchenko.viewmodel.MicrogridMapViewModel
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.launch

/**
 * Екран інтерактивної карти та GPS-моніторингу об'єктів мікрогріду (ПЗ №16, просунутий рівень).
 */
@SuppressLint("MissingPermission")
@Composable
fun MicrogridMapScreen(
    navController: NavHostController,
    viewModel: MicrogridMapViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val typeScrollState = rememberScrollState()
    val statusScrollState = rememberScrollState()

    // Перевіряємо поточний стан дозволів на геолокацію
    fun checkLocationPermissionGranted(): Boolean {
        val fineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fineGranted || coarseGranted
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true) ||
                (permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true)
        viewModel.onLocationPermissionResult(granted)
    }

    // При вході на екран перевіряємо дозвіл і за потреби запитуємо його у користувача
    LaunchedEffect(Unit) {
        val alreadyGranted = checkLocationPermissionGranted()
        viewModel.onLocationPermissionResult(alreadyGranted)
        if (!alreadyGranted) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    // Підписка на оновлення координат через FusedLocationProviderClient;
    // відписуємося в DisposableEffect при виході з екрана або втраті дозволу
    DisposableEffect(uiState.hasLocationPermission) {
        if (!uiState.hasLocationPermission) {
            onDispose { }
        } else {
            val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
            val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5_000L)
                .setMinUpdateIntervalMillis(2_000L)
                .build()

            val locationCallback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    val lastLocation = result.lastLocation ?: return
                    viewModel.updateCurrentLocation(
                        latitude = lastLocation.latitude,
                        longitude = lastLocation.longitude
                    )
                }
            }

            fusedLocationClient.lastLocation
                .addOnSuccessListener { location ->
                    if (location != null) {
                        viewModel.updateCurrentLocation(
                            latitude = location.latitude,
                            longitude = location.longitude
                        )
                    } else {
                        viewModel.updateLocationStatus("Очікування перших координат GPS...")
                    }
                }
                .addOnFailureListener {
                    viewModel.updateLocationStatus("Не вдалося отримати поточні координати GPS")
                }

            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                Looper.getMainLooper()
            )

            onDispose {
                fusedLocationClient.removeLocationUpdates(locationCallback)
            }
        }
    }

    // Початкова позиція камери мапи (поточна локація, перший доступний об'єкт або резервна точка)
    val initialFocus = uiState.currentLocation?.let { LatLng(it.latitude, it.longitude) }
        ?: uiState.visibleSites.firstOrNull()?.let { LatLng(it.latitude, it.longitude) }
        ?: LatLng(49.2331, 28.4682)

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(initialFocus, 6.2f)
    }

    // Зберігаємо стан маркерів, щоб можна було програмно відкривати InfoWindow при виборі маркера
    val markerStates = remember(uiState.visibleSites) {
        uiState.visibleSites.associate { site ->
            site.id to MarkerState(position = LatLng(site.latitude, site.longitude))
        }
    }

    var shouldShowInfoWindowForSelected by remember { mutableStateOf(false) }

    // Фокусуємо камеру на вибраному об'єкті та відкриваємо InfoWindow, якщо вибір йшов з маркера
    LaunchedEffect(uiState.selectedSite?.id, shouldShowInfoWindowForSelected) {
        val activeSite = uiState.selectedSite ?: return@LaunchedEffect
        val targetLatLng = LatLng(activeSite.latitude, activeSite.longitude)
        cameraPositionState.animate(
            update = CameraUpdateFactory.newCameraPosition(
                CameraPosition.fromLatLngZoom(targetLatLng, 11f)
            ),
            durationMs = 700
        )
        if (shouldShowInfoWindowForSelected) {
            markerStates[activeSite.id]?.showInfoWindow()
            shouldShowInfoWindowForSelected = false
        }
    }

    // При натисканні на картку в списку: виділяємо станцію, фокусуємо камеру та прокручуємо список
    fun onSiteCardClicked(site: MicrogridSiteItem) {
        val isAlreadySelected = uiState.selectedSiteId == site.id
        val nextSelectedId = if (isAlreadySelected) null else site.id
        shouldShowInfoWindowForSelected = false
        viewModel.selectSite(nextSelectedId)

        if (nextSelectedId != null) {
            val index = uiState.visibleSites.indexOfFirst { it.id == site.id }
            if (index >= 0) {
                coroutineScope.launch {
                    listState.animateScrollToItem(index = index)
                }
            }
        }
    }

    // При натисканні на маркер на мапі: виділяємо відповідну картку, прокручуємо список і показуємо InfoWindow
    fun onMapMarkerClicked(site: MicrogridSiteItem) {
        shouldShowInfoWindowForSelected = true
        viewModel.selectSite(site.id)
        val index = uiState.visibleSites.indexOfFirst { it.id == site.id }
        if (index >= 0) {
            coroutineScope.launch {
                listState.animateScrollToItem(index = index)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ScreenTitle("Карта та GPS мікрогріду (ПЗ №16)")

        // Рядок статусу GPS / дозволу
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = if (uiState.hasLocationPermission) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.errorContainer
            },
            shape = MaterialTheme.shapes.small
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = uiState.locationStatusText,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = if (uiState.hasLocationPermission) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onErrorContainer
                    },
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!uiState.hasLocationPermission) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    ) {
                        Text("Надати GPS", fontSize = 11.sp)
                    }
                }
            }
        }

        // Фільтр за типом об'єкта
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(typeScrollState),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            uiState.availableTypes.forEach { type ->
                FilterChip(
                    selected = uiState.selectedType == type,
                    onClick = { viewModel.onTypeSelected(type) },
                    label = {
                        Text(
                            text = type,
                            maxLines = 1,
                            softWrap = false,
                            fontSize = 11.sp
                        )
                    }
                )
            }
        }

        // Фільтр за статусом роботи + сортування за потужністю
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(statusScrollState),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            uiState.availableStatuses.forEach { status ->
                FilterChip(
                    selected = uiState.selectedStatus == status,
                    onClick = { viewModel.onStatusSelected(status) },
                    label = {
                        Text(
                            text = status,
                            maxLines = 1,
                            softWrap = false,
                            fontSize = 11.sp
                        )
                    }
                )
            }

            OutlinedButton(
                onClick = viewModel::togglePowerSort
            ) {
                Text(
                    text = if (uiState.sortPowerDescending) "Потужність ↓" else "Потужність ↑",
                    maxLines = 1,
                    softWrap = false,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Основний розділений блок: зліва LazyColumn карток, праворуч GoogleMap з маркерами
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Ліва панель: список об'єктів у LazyColumn
            if (uiState.visibleSites.isEmpty()) {
                Card(
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Немає об'єктів за обраним фільтром.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(
                        items = uiState.visibleSites,
                        key = { _, item -> item.id }
                    ) { _, site ->
                        val isSelected = uiState.selectedSiteId == site.id
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSiteCardClicked(site) },
                            elevation = CardDefaults.cardElevation(
                                defaultElevation = if (isSelected) 6.dp else 2.dp
                            ),
                            border = if (isSelected) {
                                BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                            } else {
                                null
                            },
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                }
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = site.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    lineHeight = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${site.type} • ${site.status}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Потужність: ${site.forecastPowerKw.toInt()} кВт",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = site.operatingParamLabel,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Права панель: інтерактивна мапа GoogleMap з маркерами та InfoWindow
            Card(
                modifier = Modifier
                    .weight(1.05f)
                    .fillMaxHeight(),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                GoogleMap(
                    modifier = Modifier.fillMaxSize(),
                    cameraPositionState = cameraPositionState,
                    uiSettings = MapUiSettings(
                        zoomControlsEnabled = true,
                        myLocationButtonEnabled = uiState.hasLocationPermission
                    )
                ) {
                    // Маркер поточної геолокації пристрою (якщо координати отримано)
                    uiState.currentLocation?.let { currentCoords ->
                        val userMarkerState = remember(currentCoords.latitude, currentCoords.longitude) {
                            MarkerState(position = LatLng(currentCoords.latitude, currentCoords.longitude))
                        }
                        Marker(
                            state = userMarkerState,
                            title = "Ви тут",
                            snippet = "Місцеположення пристрою",
                            icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)
                        )
                    }

                    // Маркери відфільтрованих і відсортованих об'єктів мікрогріду
                    uiState.visibleSites.forEach { site ->
                        val isSelected = uiState.selectedSiteId == site.id
                        val state = markerStates[site.id] ?: remember(site.id, site.latitude, site.longitude) {
                            MarkerState(position = LatLng(site.latitude, site.longitude))
                        }

                        Marker(
                            state = state,
                            title = site.name,
                            snippet = "${site.type} • ${site.status} | ${site.forecastPowerKw.toInt()} кВт",
                            icon = BitmapDescriptorFactory.defaultMarker(
                                if (isSelected) {
                                    BitmapDescriptorFactory.HUE_GREEN
                                } else {
                                    BitmapDescriptorFactory.HUE_RED
                                }
                            ),
                            onClick = {
                                onMapMarkerClicked(site)
                                false // Дозволяємо стандартному InfoWindow відкритися
                            }
                        )
                    }
                }
            }
        }

        MenuButton("Повернутися в меню") {
            navController.navigate(Screen.AdvancedScreen.MainScreen.route)
        }
    }
}