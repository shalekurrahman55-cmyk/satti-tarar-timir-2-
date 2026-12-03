package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.BangladeshClock
import com.example.util.ExportManager
import com.example.viewmodel.BuildingViewModel
import com.example.viewmodel.UiState

@Composable
fun AdminDashboardScreen(
    viewModel: BuildingViewModel,
    strings: AppStrings,
    language: AppLanguage,
    onFloorClick: (BuildingFloor) -> Unit,
    onOpenSettings: () -> Unit = {}
) {
    val metrics by viewModel.dashboardMetrics.collectAsState()
    val floorsState by viewModel.floorsState.collectAsState()
    val billsState by viewModel.billsState.collectAsState()
    val opsState by viewModel.operationsState.collectAsState()
    val auditState by viewModel.auditLogsState.collectAsState()

    val liveFloors = (floorsState as? UiState.Success)?.data ?: emptyList()
    val displayFloors = liveFloors.ifEmpty { SampleBuildingDefaults.defaultSampleFloors() }
    val hasSampleData = displayFloors.any { it.sampleData }

    val bills = (billsState as? UiState.Success)?.data ?: emptyList()
    val ops = (opsState as? UiState.Success)?.data ?: emptyList()
    val logs = (auditState as? UiState.Success)?.data ?: emptyList()

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (hasSampleData) {
            item { SampleDataWarningBanner(strings.sampleDataBanner) }
        }

        if (liveFloors.isEmpty()) {
            item {
                Button(
                    onClick = { viewModel.seedSampleData(strings.successSaved) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("seed_sample_data_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) {
                    Icon(Icons.Filled.AutoFixHigh, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.seedSampleData)
                }
            }
        }

        item { BangladeshDigitalClockCard(strings = strings, language = language) }

        item {
            OutlinedButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("dashboard_open_settings_btn")
            ) {
                Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (language == AppLanguage.BN) {
                        "ভবনের নাম, ঠিকানা ও অ্যাডমিন Gmail সেটিংস"
                    } else {
                        "Building Name, Address & Admin Gmail Settings"
                    }
                )
            }
        }

        // KPI Grid (2 columns per row cleanly)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMiniCard(strings.totalFloors, "${metrics.totalResidentialFloors}", SkyBluePrimary, Modifier.weight(1f))
                    KpiMiniCard(strings.totalApartments, "${metrics.totalApartments}", DeepTealBrand, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMiniCard(strings.rentalUnits, "${metrics.rentalApartments}", SkyBluePrimary, Modifier.weight(1f))
                    KpiMiniCard(strings.ownerUnits, "${metrics.ownerOccupiedApartments}", EmeraldPrimary, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMiniCard(strings.totalResidents, "${metrics.totalResidents}", EmeraldPrimary, Modifier.weight(1f))
                    KpiMiniCard(strings.totalStaff, "${metrics.totalStaff}", IndigoAccent, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMiniCard(strings.monthlyIncome, BangladeshClock.formatCurrency(metrics.monthlyIncome), EmeraldPrimary, Modifier.weight(1f))
                    KpiMiniCard(strings.monthlyExpense, BangladeshClock.formatCurrency(metrics.monthlyExpenses), RoseDanger, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMiniCard(strings.rentCollection, BangladeshClock.formatCurrency(metrics.rentCollection), SkyBluePrimary, Modifier.weight(1f))
                    KpiMiniCard(strings.serviceCharge, BangladeshClock.formatCurrency(metrics.serviceChargeCollection), DeepTealBrand, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMiniCard(strings.outstandingBills, BangladeshClock.formatCurrency(metrics.outstandingPayments), AmberWarning, Modifier.weight(1f))
                    KpiMiniCard(strings.pendingComplaints, "${metrics.pendingComplaints}", RoseDanger, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMiniCard(
                        if (language == AppLanguage.BN) "রক্ষণাবেক্ষণ ব্যয়" else "Maintenance Exp.",
                        BangladeshClock.formatCurrency(metrics.maintenanceExpenses),
                        DeepTealBrand,
                        Modifier.weight(1f)
                    )
                    KpiMiniCard(
                        if (language == AppLanguage.BN) "জেনারেটর জ্বালানি" else "Generator Fuel",
                        BangladeshClock.formatCurrency(metrics.generatorFuelExpenses),
                        AmberWarning,
                        Modifier.weight(1f)
                    )
                }
            }
        }

        // Interactive 3D Building Visualization
        item {
            Interactive3DTowerCard(
                floors = displayFloors,
                strings = strings,
                language = language,
                selectedFloorId = null,
                onFloorSelected = onFloorClick
            )
        }

        // Financial Chart: Income by Month
        item {
            val incomeByMonth = bills.groupBy { it.monthKey }
                .entries.sortedBy { it.key }.takeLast(5)
                .map { it.key.takeLast(2) + "/" + it.key.take(4).takeLast(2) to it.value.sumOf { b -> b.paidAmount } }
            FinancialBarChartCard(
                title = strings.monthlyIncome,
                items = incomeByMonth,
                barColor = EmeraldPrimary
            )
        }

        // Expense Chart by Operations Module
        item {
            val expByModule = ops.groupBy { OperationModuleType.fromRaw(it.moduleType).name.take(5) }
                .entries.take(5)
                .map { it.key to it.value.sumOf { op -> op.totalAmount } }
            FinancialBarChartCard(
                title = strings.monthlyExpense,
                items = expByModule,
                barColor = SkyBluePrimary
            )
        }

        // Recent Admin Activities
        if (logs.isNotEmpty()) {
            item {
                GlassCard {
                    Text(
                        text = if (language == AppLanguage.BN) "সাম্প্রতিক কার্যক্রম" else "Recent Administrative Activities",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(Modifier.height(8.dp))
                    logs.take(5).forEach { log ->
                        Text("• ${log.action}: ${log.summary}", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiMiniCard(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = MutedText, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = accent,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun FloorsManagementScreen(
    viewModel: BuildingViewModel,
    strings: AppStrings,
    language: AppLanguage,
    selectedFloorId: String?,
    onSelectFloor: (String?) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val floorsState by viewModel.floorsState.collectAsState()
    val billsState by viewModel.billsState.collectAsState()
    val liveFloors = (floorsState as? UiState.Success)?.data ?: emptyList()
    val floors = (liveFloors.ifEmpty { SampleBuildingDefaults.defaultSampleFloors() }).sortedByDescending { it.floorNumber }
    val bills = (billsState as? UiState.Success)?.data ?: emptyList()

    var searchQuery by remember { mutableStateOf("") }
    var filterType by remember { mutableStateOf("ALL") }

    val activeFloor = floors.firstOrNull { it.id == selectedFloorId }

    if (activeFloor != null) {
        FloorDetailFolderView(
            floor = activeFloor,
            floorBills = bills.filter { it.floorId == activeFloor.id },
            strings = strings,
            language = language,
            onBack = { onSelectFloor(null) },
            onSaveFloor = { updated -> viewModel.saveFloor(updated, strings.successSaved) },
            onExportPdf = {
                val lines = listOf(
                    "Floor: ${activeFloor.floorLabelEn} / ${activeFloor.floorLabelBn}",
                    "Apartment: ${activeFloor.apartmentName}",
                    "Occupancy: ${activeFloor.occupancyType}",
                    "Owner: ${activeFloor.ownerName} (${activeFloor.ownerPhone})",
                    "Tenant: ${activeFloor.tenantName} (${activeFloor.tenantPhone})",
                    "Family Members: ${activeFloor.familyMembers}",
                    "Monthly Rent: BDT ${activeFloor.monthlyRent.toLong()}",
                    "Service Charge: BDT ${activeFloor.serviceCharge.toLong()}",
                    "Gas Meter: ${activeFloor.gasMeterNo} | DESCO Meter: ${activeFloor.elecMeterNo}",
                    "Notes: ${activeFloor.notes}"
                )
                ExportManager.exportTextReportToPdf(
                    context = context,
                    fileName = "floor_${activeFloor.id}",
                    title = "Floor Folder — ${activeFloor.floorLabelEn}",
                    subtitle = activeFloor.apartmentName,
                    lines = lines
                ).onSuccess { file ->
                    ExportManager.shareFile(context, file, "application/pdf", strings.exportPdf)
                }.onFailure { onShowMessage(it.localizedMessage ?: "Export failed") }
            }
        )
        return
    }

    val filtered = floors.filter { fl ->
        val matchesText = searchQuery.isBlank() ||
            fl.floorLabelEn.contains(searchQuery, true) ||
            fl.floorLabelBn.contains(searchQuery, true) ||
            fl.apartmentName.contains(searchQuery, true) ||
            fl.ownerName.contains(searchQuery, true) ||
            fl.tenantName.contains(searchQuery, true)
        val matchesType = filterType == "ALL" || fl.occupancyType == filterType
        matchesText && matchesType
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text(strings.searchPlaceholder) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(selected = filterType == "ALL", onClick = { filterType = "ALL" }, label = { Text(strings.filterAll) })
                }
                item {
                    FilterChip(selected = filterType == OccupancyType.RENTAL.name, onClick = { filterType = OccupancyType.RENTAL.name }, label = { Text(strings.rental) })
                }
                item {
                    FilterChip(selected = filterType == OccupancyType.OWNER_OCCUPIED.name, onClick = { filterType = OccupancyType.OWNER_OCCUPIED.name }, label = { Text(strings.ownerOccupied) })
                }
                item {
                    FilterChip(selected = filterType == OccupancyType.MANAGEMENT.name, onClick = { filterType = OccupancyType.MANAGEMENT.name }, label = { Text(strings.managementArea) })
                }
            }
        }
        items(filtered, key = { it.id }) { fl ->
            GlassCard(
                onClick = { onSelectFloor(fl.id) },
                modifier = Modifier.testTag("floor_folder_${fl.id}")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = SkyBluePrimary)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (language == AppLanguage.BN) fl.floorLabelBn else fl.floorLabelEn,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(fl.apartmentName, style = MaterialTheme.typography.bodyMedium, color = EmeraldPrimary)
                            Text(
                                text = if (fl.occupancyType == OccupancyType.RENTAL.name) {
                                    "Tenant: ${fl.tenantName.ifBlank { "-" }} • Rent: ${BangladeshClock.formatCurrency(fl.monthlyRent)}"
                                } else {
                                    "Owner: ${fl.ownerName.ifBlank { "-" }}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MutedText
                            )
                        }
                    }
                    Icon(Icons.Filled.ChevronRight, contentDescription = null)
                }
            }
        }
    }
}

@Composable
private fun FloorDetailFolderView(
    floor: BuildingFloor,
    floorBills: List<MonthlyBill>,
    strings: AppStrings,
    language: AppLanguage,
    onBack: () -> Unit,
    onSaveFloor: (BuildingFloor) -> Unit,
    onExportPdf: () -> Unit
) {
    var floorLabelBn by remember(floor.id) { mutableStateOf(floor.floorLabelBn) }
    var floorLabelEn by remember(floor.id) { mutableStateOf(floor.floorLabelEn) }
    var apartmentName by remember(floor.id) { mutableStateOf(floor.apartmentName) }
    var occupancyType by remember(floor.id) { mutableStateOf(floor.occupancyType) }
    var ownerName by remember(floor.id) { mutableStateOf(floor.ownerName) }
    var ownerPhone by remember(floor.id) { mutableStateOf(floor.ownerPhone) }
    var tenantName by remember(floor.id) { mutableStateOf(floor.tenantName) }
    var tenantPhone by remember(floor.id) { mutableStateOf(floor.tenantPhone) }
    var familyMembers by remember(floor.id) { mutableStateOf(floor.familyMembers.toString()) }
    var monthlyRent by remember(floor.id) { mutableStateOf(floor.monthlyRent.toLong().toString()) }
    var serviceCharge by remember(floor.id) { mutableStateOf(floor.serviceCharge.toLong().toString()) }
    var gasMeterNo by remember(floor.id) { mutableStateOf(floor.gasMeterNo) }
    var elecMeterNo by remember(floor.id) { mutableStateOf(floor.elecMeterNo) }
    var residentUid by remember(floor.id) { mutableStateOf(floor.residentUid) }
    var notes by remember(floor.id) { mutableStateOf(floor.notes) }
    var photos by remember(floor.id) { mutableStateOf(floor.photoUris) }
    var docs by remember(floor.id) { mutableStateOf(floor.documentNames) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(5)
    ) { uris: List<Uri> ->
        photos = (photos + uris.map { it.toString() }).distinct().take(10)
    }

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { docs = (docs + it.lastPathSegment.orEmpty().ifBlank { "Document.pdf" }).distinct().take(10) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    Spacer(Modifier.width(4.dp))
                    Text(if (language == AppLanguage.BN) "সকল তলা" else "All Floors")
                }
                OutlinedButton(onClick = onExportPdf) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.exportPdf)
                }
            }
        }

        item {
            GlassCard {
                Text(
                    text = if (language == AppLanguage.BN) floor.floorLabelBn else floor.floorLabelEn,
                    style = MaterialTheme.typography.headlineSmall,
                    color = DeepTealBrand
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(value = floorLabelBn, onValueChange = { floorLabelBn = it }, label = { Text("Floor Name (বাংলা)") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = floorLabelEn, onValueChange = { floorLabelEn = it }, label = { Text("Floor Name (English)") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = apartmentName, onValueChange = { apartmentName = it }, label = { Text("Apartment Name") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))

                Text("Occupancy Type", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OccupancyType.entries.forEach { occ ->
                        FilterChip(
                            selected = occupancyType == occ.name,
                            onClick = { occupancyType = occ.name },
                            label = {
                                Text(
                                    when (occ) {
                                        OccupancyType.RENTAL -> strings.rental
                                        OccupancyType.OWNER_OCCUPIED -> strings.ownerOccupied
                                        OccupancyType.MANAGEMENT -> strings.managementArea
                                    }
                                )
                            }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = ownerName, onValueChange = { ownerName = it }, label = { Text("Owner Name") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = ownerPhone, onValueChange = { ownerPhone = it }, label = { Text("Owner Mobile") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = tenantName, onValueChange = { tenantName = it }, label = { Text("Tenant Name") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = tenantPhone, onValueChange = { tenantPhone = it }, label = { Text("Tenant Mobile") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = familyMembers, onValueChange = { familyMembers = it }, label = { Text("Family") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = monthlyRent, onValueChange = { monthlyRent = it }, label = { Text("Rent (৳)") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = serviceCharge, onValueChange = { serviceCharge = it }, label = { Text("Service (৳)") }, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = gasMeterNo, onValueChange = { gasMeterNo = it }, label = { Text("Gas Meter") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = elecMeterNo, onValueChange = { elecMeterNo = it }, label = { Text("DESCO Meter") }, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = residentUid, onValueChange = { residentUid = it }, label = { Text("Linked Resident Auth UID (optional)") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth(), minLines = 2)

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Photos (${photos.size})")
                    }
                    OutlinedButton(
                        onClick = { docPicker.launch(arrayOf("application/pdf", "image/*")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Docs (${docs.size})")
                    }
                }
                if (photos.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(photos) { uriStr ->
                            AsyncImage(model = uriStr, contentDescription = "Floor Photo", modifier = Modifier.size(64.dp))
                        }
                    }
                }
                if (docs.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    docs.forEach { d -> Text("📄 $d", style = MaterialTheme.typography.labelMedium) }
                }

                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        onSaveFloor(
                            floor.copy(
                                floorLabelBn = floorLabelBn,
                                floorLabelEn = floorLabelEn,
                                apartmentName = apartmentName,
                                occupancyType = occupancyType,
                                ownerName = ownerName,
                                ownerPhone = ownerPhone,
                                tenantName = tenantName,
                                tenantPhone = tenantPhone,
                                familyMembers = familyMembers.toLongOrNull() ?: 0L,
                                monthlyRent = monthlyRent.toDoubleOrNull() ?: 0.0,
                                serviceCharge = serviceCharge.toDoubleOrNull() ?: 0.0,
                                gasMeterNo = gasMeterNo,
                                elecMeterNo = elecMeterNo,
                                residentUid = residentUid,
                                notes = notes,
                                photoUris = photos,
                                documentNames = docs,
                                sampleData = false
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("save_floor_btn")
                ) {
                    Text(strings.save)
                }
            }
        }

        item {
            Text(
                text = if (language == AppLanguage.BN) "এই তলার বিল ইতিহাস (${floorBills.size})" else "Monthly Billing History (${floorBills.size})",
                style = MaterialTheme.typography.titleMedium
            )
        }
        items(floorBills, key = { it.id }) { b ->
            GlassCard {
                Text("${b.monthKey} — Total ${BangladeshClock.formatCurrency(b.totalBill)} | Paid ${BangladeshClock.formatCurrency(b.paidAmount)} (${b.paymentStatus})")
            }
        }
    }
}
