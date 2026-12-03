package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
fun ResidentsManagementScreen(
    viewModel: BuildingViewModel,
    strings: AppStrings,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.residentsState.collectAsState()
    val list = (state as? UiState.Success)?.data ?: emptyList()

    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") }
    var editing by remember { mutableStateOf<ResidentRecord?>(null) }
    var deletingId by remember { mutableStateOf<String?>(null) }

    val filtered = list.filter { r ->
        val matchesText = search.isBlank() ||
            r.fullName.contains(search, true) ||
            r.floorId.contains(search, true) ||
            r.apartmentNo.contains(search, true) ||
            r.mobile.contains(search, true)
        val matchesFilter = when (filter) {
            "OWNER" -> r.occupancyType == ResidentType.OWNER.name && r.status == ResidentStatus.ACTIVE.name
            "TENANT" -> r.occupancyType == ResidentType.TENANT.name && r.status == ResidentStatus.ACTIVE.name
            "FORMER" -> r.status == ResidentStatus.FORMER.name
            else -> true
        }
        matchesText && matchesFilter
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { editing = ResidentRecord() },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("add_resident_btn")
            ) {
                Icon(Icons.Filled.PersonAdd, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(strings.add)
            }
            OutlinedButton(
                onClick = {
                    ExportManager.exportCsv(
                        context = context,
                        fileName = "residents_directory",
                        headers = listOf("Name", "Type", "Status", "Floor", "Apartment", "Mobile", "Family", "Rent", "Service", "MoveIn", "MoveOut"),
                        rows = filtered.map {
                            listOf(it.fullName, it.occupancyType, it.status, it.floorId, it.apartmentNo, it.mobile, it.familyMembers.toString(), it.monthlyRent.toLong().toString(), it.serviceCharge.toLong().toString(), it.moveInDate, it.moveOutDate)
                        }
                    ).onSuccess { f -> ExportManager.shareFile(context, f, "text/csv", strings.exportCsv) }
                        .onFailure { onShowMessage(it.localizedMessage ?: "Export failed") }
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.Download, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("CSV")
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            placeholder = { Text(strings.searchPlaceholder) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Spacer(Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("ALL" to strings.filterAll, "OWNER" to "Owner", "TENANT" to "Tenant", "FORMER" to "History").forEach { (k, lbl) ->
                item { FilterChip(selected = filter == k, onClick = { filter = k }, label = { Text(lbl) }) }
            }
        }
        Spacer(Modifier.height(8.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(filtered, key = { it.id }) { res ->
                GlassCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(res.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${res.apartmentNo} (${res.floorId}) • ${res.occupancyType} • ${res.status}", style = MaterialTheme.typography.bodyMedium, color = EmeraldPrimary)
                            Text("Mobile: ${res.mobile} | Family: ${res.familyMembers}", style = MaterialTheme.typography.bodyMedium)
                            Text("Rent: ${BangladeshClock.formatCurrency(res.monthlyRent)} | Service: ${BangladeshClock.formatCurrency(res.serviceCharge)}", style = MaterialTheme.typography.labelMedium, color = MutedText)
                        }
                        Row {
                            IconButton(onClick = { editing = res }) {
                                Icon(Icons.Filled.Edit, contentDescription = strings.edit)
                            }
                            IconButton(onClick = { deletingId = res.id }) {
                                Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = RoseDanger)
                            }
                        }
                    }
                }
            }
        }
    }

    editing?.let { current ->
        ResidentEditorDialog(
            initial = current,
            strings = strings,
            onDismiss = { editing = null },
            onSave = { updated ->
                viewModel.saveResident(updated, strings.successSaved)
                editing = null
            }
        )
    }

    deletingId?.let { id ->
        ConfirmDeleteDialog(
            title = strings.confirmDeleteTitle,
            message = strings.confirmDeleteMessage,
            confirmText = strings.confirm,
            cancelText = strings.cancel,
            onConfirm = {
                viewModel.deleteResident(id, strings.successDeleted)
                deletingId = null
            },
            onDismiss = { deletingId = null }
        )
    }
}

@Composable
private fun ResidentEditorDialog(
    initial: ResidentRecord,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSave: (ResidentRecord) -> Unit
) {
    var fullName by remember { mutableStateOf(initial.fullName) }
    var mobile by remember { mutableStateOf(initial.mobile) }
    var altMobile by remember { mutableStateOf(initial.altMobile) }
    var floorId by remember { mutableStateOf(initial.floorId.ifBlank { "floor_1" }) }
    var apartmentNo by remember { mutableStateOf(initial.apartmentNo.ifBlank { "Unit 1A" }) }
    var familyMembers by remember { mutableStateOf(initial.familyMembers.toString()) }
    var occupancyType by remember { mutableStateOf(initial.occupancyType) }
    var status by remember { mutableStateOf(initial.status) }
    var address by remember { mutableStateOf(initial.permanentAddress) }
    var moveIn by remember { mutableStateOf(initial.moveInDate.ifBlank { BangladeshClock.now().isoDate }) }
    var moveOut by remember { mutableStateOf(initial.moveOutDate) }
    var rent by remember { mutableStateOf(initial.monthlyRent.toLong().toString()) }
    var service by remember { mutableStateOf(initial.serviceCharge.toLong().toString()) }
    var emergency by remember { mutableStateOf(initial.emergencyContact) }
    var residentUid by remember { mutableStateOf(initial.residentUid) }
    var notes by remember { mutableStateOf(initial.notes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) strings.add else strings.edit) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name*") })
                OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text("Mobile*") })
                OutlinedTextField(value = altMobile, onValueChange = { altMobile = it }, label = { Text("Alt Mobile") })
                OutlinedTextField(value = floorId, onValueChange = { floorId = it }, label = { Text("Floor ID (e.g. floor_1)") })
                OutlinedTextField(value = apartmentNo, onValueChange = { apartmentNo = it }, label = { Text("Apartment No") })
                OutlinedTextField(value = familyMembers, onValueChange = { familyMembers = it }, label = { Text("Family Members") })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ResidentType.entries.forEach { t ->
                        FilterChip(selected = occupancyType == t.name, onClick = { occupancyType = t.name }, label = { Text(t.name) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ResidentStatus.entries.forEach { s ->
                        FilterChip(selected = status == s.name, onClick = { status = s.name }, label = { Text(s.name) })
                    }
                }
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Permanent Address") })
                OutlinedTextField(value = moveIn, onValueChange = { moveIn = it }, label = { Text("Move-in Date") })
                OutlinedTextField(value = moveOut, onValueChange = { moveOut = it }, label = { Text("Move-out Date") })
                OutlinedTextField(value = rent, onValueChange = { rent = it }, label = { Text("Monthly Rent (৳)") })
                OutlinedTextField(value = service, onValueChange = { service = it }, label = { Text("Service Charge (৳)") })
                OutlinedTextField(value = emergency, onValueChange = { emergency = it }, label = { Text("Emergency Contact") })
                OutlinedTextField(value = residentUid, onValueChange = { residentUid = it }, label = { Text("Resident Auth UID (optional)") })
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") })
            }
        },
        confirmButton = {
            Button(onClick = {
                if (fullName.isNotBlank() && mobile.isNotBlank()) {
                    onSave(
                        initial.copy(
                            fullName = fullName,
                            mobile = mobile,
                            altMobile = altMobile,
                            floorId = floorId,
                            apartmentNo = apartmentNo,
                            familyMembers = familyMembers.toLongOrNull() ?: 1L,
                            occupancyType = occupancyType,
                            status = status,
                            permanentAddress = address,
                            moveInDate = moveIn,
                            moveOutDate = moveOut,
                            monthlyRent = rent.toDoubleOrNull() ?: 0.0,
                            serviceCharge = service.toDoubleOrNull() ?: 0.0,
                            emergencyContact = emergency,
                            residentUid = residentUid,
                            notes = notes,
                            sampleData = false
                        )
                    )
                }
            }) { Text(strings.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}

@Composable
fun BillingManagementScreen(
    viewModel: BuildingViewModel,
    strings: AppStrings,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val billsState by viewModel.billsState.collectAsState()
    val floorsState by viewModel.floorsState.collectAsState()
    val selectedMonth by viewModel.selectedMonthKey.collectAsState()

    val bills = (billsState as? UiState.Success)?.data ?: emptyList()
    val floors = (floorsState as? UiState.Success)?.data ?: SampleBuildingDefaults.defaultSampleFloors()
    var filterMonth by remember { mutableStateOf(selectedMonth) }
    var filterStatus by remember { mutableStateOf("ALL") }
    var editingBill by remember { mutableStateOf<MonthlyBill?>(null) }
    var deletingBillId by remember { mutableStateOf<String?>(null) }

    val filtered = bills.filter { b ->
        val mMonth = filterMonth.isBlank() || b.monthKey == filterMonth
        val mStatus = filterStatus == "ALL" || b.paymentStatus == filterStatus
        mMonth && mStatus
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = filterMonth,
                onValueChange = { filterMonth = it; viewModel.setSelectedMonth(it) },
                label = { Text("Month (YYYY-MM)") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            Button(
                onClick = {
                    val f1 = floors.firstOrNull { it.floorNumber == 1L }
                    editingBill = MonthlyBill(
                        monthKey = filterMonth.ifBlank { BangladeshClock.now().monthKey },
                        floorId = f1?.id ?: "floor_1",
                        apartmentNo = f1?.apartmentName ?: "Unit 1A",
                        rentAmount = f1?.monthlyRent ?: 28000.0,
                        serviceCharge = f1?.serviceCharge ?: 3500.0,
                        gasMeterNo = f1?.gasMeterNo ?: "TITAS-101",
                        elecMeterNo = f1?.elecMeterNo ?: "DESCO-101",
                        residentUid = f1?.residentUid ?: ""
                    )
                },
                modifier = Modifier.heightIn(min = 52.dp).testTag("add_bill_btn")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text(strings.add)
            }
        }
        Spacer(Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("ALL" to strings.filterAll, "PAID" to strings.paid, "PARTIAL" to strings.partial, "UNPAID" to strings.unpaid).forEach { (k, lbl) ->
                item { FilterChip(selected = filterStatus == k, onClick = { filterStatus = k }, label = { Text(lbl) }) }
            }
        }
        Spacer(Modifier.height(8.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(filtered, key = { it.id }) { bill ->
                GlassCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text("${bill.monthKey} • ${bill.apartmentNo}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Rent: ${BangladeshClock.formatCurrency(bill.rentAmount)} | Service: ${BangladeshClock.formatCurrency(bill.serviceCharge)}", style = MaterialTheme.typography.bodyMedium)
                            Text("Gas: ${bill.gasConsumption} (${BangladeshClock.formatCurrency(bill.gasBill)}) | DESCO: ${bill.elecConsumption} kWh (${BangladeshClock.formatCurrency(bill.elecBill)})", style = MaterialTheme.typography.bodyMedium)
                            Text("Total: ${BangladeshClock.formatCurrency(bill.totalBill)} | Paid: ${BangladeshClock.formatCurrency(bill.paidAmount)} | Due: ${BangladeshClock.formatCurrency(bill.outstandingAmount)}", style = MaterialTheme.typography.titleMedium, color = DeepTealBrand)
                        }
                        AssistChip(onClick = {}, label = { Text(bill.paymentStatus) })
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(onClick = { editingBill = bill }) {
                            Icon(Icons.Filled.Edit, contentDescription = strings.edit)
                        }
                        IconButton(onClick = { deletingBillId = bill.id }) {
                            Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = RoseDanger)
                        }
                        OutlinedButton(onClick = {
                            ExportManager.exportTextReportToPdf(
                                context,
                                "bill_${bill.monthKey}_${bill.floorId}",
                                "Monthly Apartment Bill — ${bill.apartmentNo}",
                                "Month: ${bill.monthKey}",
                                ExportManager.buildBillLines(bill)
                            ).onSuccess { f -> ExportManager.shareFile(context, f, "application/pdf", strings.exportPdf) }
                                .onFailure { onShowMessage(it.localizedMessage ?: "PDF failed") }
                        }) { Text("PDF") }
                        OutlinedButton(onClick = {
                            ExportManager.exportTextReportToPdf(
                                context,
                                "print_${bill.monthKey}_${bill.floorId}",
                                "Monthly Apartment Bill — ${bill.apartmentNo}",
                                "Month: ${bill.monthKey}",
                                ExportManager.buildBillLines(bill)
                            ).onSuccess { f -> ExportManager.printPdfFile(context, f, "Bill_${bill.monthKey}") }
                        }) { Text(strings.printDoc) }
                    }
                }
            }
        }
    }

    editingBill?.let { bill ->
        BillEditorDialog(
            initial = bill,
            strings = strings,
            onDismiss = { editingBill = null },
            onSave = { updated ->
                viewModel.saveBill(updated, strings.successSaved)
                editingBill = null
            }
        )
    }

    deletingBillId?.let { id ->
        ConfirmDeleteDialog(
            title = strings.confirmDeleteTitle,
            message = strings.confirmDeleteMessage,
            confirmText = strings.confirm,
            cancelText = strings.cancel,
            onConfirm = {
                viewModel.deleteBill(id, strings.successDeleted)
                deletingBillId = null
            },
            onDismiss = { deletingBillId = null }
        )
    }
}

@Composable
private fun BillEditorDialog(
    initial: MonthlyBill,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSave: (MonthlyBill) -> Unit
) {
    var monthKey by remember { mutableStateOf(initial.monthKey) }
    var floorId by remember { mutableStateOf(initial.floorId) }
    var aptNo by remember { mutableStateOf(initial.apartmentNo) }
    var residentUid by remember { mutableStateOf(initial.residentUid) }
    var rent by remember { mutableStateOf(initial.rentAmount.toLong().toString()) }
    var service by remember { mutableStateOf(initial.serviceCharge.toLong().toString()) }
    var additional by remember { mutableStateOf(initial.additionalCharges.toLong().toString()) }
    var gasMeter by remember { mutableStateOf(initial.gasMeterNo) }
    var gasPrev by remember { mutableStateOf(initial.gasPrevReading.toString()) }
    var gasCurr by remember { mutableStateOf(initial.gasCurrReading.toString()) }
    var gasLoadQty by remember { mutableStateOf(initial.gasLoadingQty.toString()) }
    var gasLoadAmt by remember { mutableStateOf(initial.gasLoadingAmount.toLong().toString()) }
    var gasBill by remember { mutableStateOf(initial.gasBill.toLong().toString()) }
    var elecMeter by remember { mutableStateOf(initial.elecMeterNo) }
    var elecPrev by remember { mutableStateOf(initial.elecPrevReading.toString()) }
    var elecCurr by remember { mutableStateOf(initial.elecCurrReading.toString()) }
    var elecBill by remember { mutableStateOf(initial.elecBill.toLong().toString()) }
    var garbage by remember { mutableStateOf(initial.garbageFee.toLong().toString()) }
    var water by remember { mutableStateOf(initial.waterBill.toLong().toString()) }
    var cleaning by remember { mutableStateOf(initial.cleaningFee.toLong().toString()) }
    var maintenance by remember { mutableStateOf(initial.maintenanceFee.toLong().toString()) }
    var other by remember { mutableStateOf(initial.otherCharges.toLong().toString()) }
    var paid by remember { mutableStateOf(initial.paidAmount.toLong().toString()) }
    var payMethod by remember { mutableStateOf(initial.paymentMethod) }
    var payDate by remember { mutableStateOf(initial.paymentDate) }
    var notes by remember { mutableStateOf(initial.notes) }

    val gasCons = ((gasCurr.toDoubleOrNull() ?: 0.0) - (gasPrev.toDoubleOrNull() ?: 0.0)).coerceAtLeast(0.0)
    val elecCons = ((elecCurr.toDoubleOrNull() ?: 0.0) - (elecPrev.toDoubleOrNull() ?: 0.0)).coerceAtLeast(0.0)
    val totalPreview = (rent.toDoubleOrNull() ?: 0.0) + (service.toDoubleOrNull() ?: 0.0) + (additional.toDoubleOrNull() ?: 0.0) +
        (gasBill.toDoubleOrNull() ?: 0.0) + (elecBill.toDoubleOrNull() ?: 0.0) + (garbage.toDoubleOrNull() ?: 0.0) +
        (water.toDoubleOrNull() ?: 0.0) + (cleaning.toDoubleOrNull() ?: 0.0) + (maintenance.toDoubleOrNull() ?: 0.0) + (other.toDoubleOrNull() ?: 0.0)
    val duePreview = (totalPreview - (paid.toDoubleOrNull() ?: 0.0)).coerceAtLeast(0.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Monthly Bill (${monthKey})") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Total: ৳${totalPreview.toLong()} | Due: ৳${duePreview.toLong()}", fontWeight = FontWeight.Bold, color = DeepTealBrand)
                OutlinedTextField(value = monthKey, onValueChange = { monthKey = it }, label = { Text("Month (YYYY-MM)") }, enabled = initial.id.isBlank())
                OutlinedTextField(value = floorId, onValueChange = { floorId = it }, label = { Text("Floor ID") })
                OutlinedTextField(value = aptNo, onValueChange = { aptNo = it }, label = { Text("Apartment No") })
                OutlinedTextField(value = residentUid, onValueChange = { residentUid = it }, label = { Text("Resident UID (for resident portal)") })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = rent, onValueChange = { rent = it }, label = { Text("Rent") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = service, onValueChange = { service = it }, label = { Text("Service") }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = gasMeter, onValueChange = { gasMeter = it }, label = { Text("Gas Meter No") })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = gasPrev, onValueChange = { gasPrev = it }, label = { Text("Gas Prev") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = gasCurr, onValueChange = { gasCurr = it }, label = { Text("Gas Curr") }, modifier = Modifier.weight(1f))
                }
                Text("Gas Consumption: $gasCons", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = gasLoadQty, onValueChange = { gasLoadQty = it }, label = { Text("Gas Load Qty") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = gasBill, onValueChange = { gasBill = it }, label = { Text("Gas Bill") }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = elecMeter, onValueChange = { elecMeter = it }, label = { Text("DESCO Meter No") })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = elecPrev, onValueChange = { elecPrev = it }, label = { Text("DESCO Prev") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = elecCurr, onValueChange = { elecCurr = it }, label = { Text("DESCO Curr") }, modifier = Modifier.weight(1f))
                }
                Text("DESCO Consumption: $elecCons kWh", style = MaterialTheme.typography.labelMedium)
                OutlinedTextField(value = elecBill, onValueChange = { elecBill = it }, label = { Text("DESCO Bill (৳)") })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = water, onValueChange = { water = it }, label = { Text("Water") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = garbage, onValueChange = { garbage = it }, label = { Text("Garbage") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = cleaning, onValueChange = { cleaning = it }, label = { Text("Cleaning") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = maintenance, onValueChange = { maintenance = it }, label = { Text("Maint.") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = additional, onValueChange = { additional = it }, label = { Text("Additional") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = other, onValueChange = { other = it }, label = { Text("Other") }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = paid, onValueChange = { paid = it }, label = { Text("Paid Amount (৳)") })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = payMethod, onValueChange = { payMethod = it }, label = { Text("Method") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = payDate, onValueChange = { payDate = it }, label = { Text("Pay Date") }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") })
            }
        },
        confirmButton = {
            Button(onClick = {
                if (monthKey.isNotBlank() && floorId.isNotBlank()) {
                    onSave(
                        initial.copy(
                            monthKey = monthKey,
                            floorId = floorId,
                            apartmentNo = aptNo,
                            residentUid = residentUid,
                            rentAmount = rent.toDoubleOrNull() ?: 0.0,
                            serviceCharge = service.toDoubleOrNull() ?: 0.0,
                            additionalCharges = additional.toDoubleOrNull() ?: 0.0,
                            gasMeterNo = gasMeter,
                            gasPrevReading = gasPrev.toDoubleOrNull() ?: 0.0,
                            gasCurrReading = gasCurr.toDoubleOrNull() ?: 0.0,
                            gasLoadingQty = gasLoadQty.toDoubleOrNull() ?: 0.0,
                            gasLoadingAmount = gasLoadAmt.toDoubleOrNull() ?: 0.0,
                            gasBill = gasBill.toDoubleOrNull() ?: 0.0,
                            elecMeterNo = elecMeter,
                            elecPrevReading = elecPrev.toDoubleOrNull() ?: 0.0,
                            elecCurrReading = elecCurr.toDoubleOrNull() ?: 0.0,
                            elecBill = elecBill.toDoubleOrNull() ?: 0.0,
                            garbageFee = garbage.toDoubleOrNull() ?: 0.0,
                            waterBill = water.toDoubleOrNull() ?: 0.0,
                            cleaningFee = cleaning.toDoubleOrNull() ?: 0.0,
                            maintenanceFee = maintenance.toDoubleOrNull() ?: 0.0,
                            otherCharges = other.toDoubleOrNull() ?: 0.0,
                            paidAmount = paid.toDoubleOrNull() ?: 0.0,
                            paymentMethod = payMethod,
                            paymentDate = payDate,
                            notes = notes,
                            sampleData = false
                        )
                    )
                }
            }) { Text(strings.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}

@Composable
fun OperationsManagementScreen(
    viewModel: BuildingViewModel,
    strings: AppStrings,
    language: AppLanguage,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val opsState by viewModel.operationsState.collectAsState()
    val allOps = (opsState as? UiState.Success)?.data ?: emptyList()

    var selectedModule by remember { mutableStateOf(OperationModuleType.GAS_LOADING) }
    var search by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<OperationRecord?>(null) }
    var deletingId by remember { mutableStateOf<String?>(null) }

    val filtered = allOps.filter { op ->
        op.moduleType == selectedModule.name && (
            search.isBlank() ||
                op.title.contains(search, true) ||
                op.providerOrSupplier.contains(search, true) ||
                op.recordDate.contains(search, true)
            )
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(OperationModuleType.entries) { mod ->
                FilterChip(
                    selected = selectedModule == mod,
                    onClick = { selectedModule = mod },
                    label = { Text(if (language == AppLanguage.BN) mod.labelBn else mod.labelEn) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    editing = OperationRecord(
                        moduleType = selectedModule.name,
                        recordDate = BangladeshClock.now().isoDate
                    )
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text(strings.add)
            }
            OutlinedButton(
                onClick = {
                    ExportManager.exportCsv(
                        context,
                        "operations_${selectedModule.name.lowercase()}",
                        listOf("Date", "Title", "Supplier", "Qty", "Amount", "Hours/Meter", "Balance", "Status"),
                        filtered.map { listOf(it.recordDate, it.title, it.providerOrSupplier, it.quantity.toString(), it.totalAmount.toLong().toString(), it.meterOrHours.toString(), it.remainingBalance.toString(), it.status) }
                    ).onSuccess { f -> ExportManager.shareFile(context, f, "text/csv", strings.exportCsv) }
                        .onFailure { onShowMessage(it.localizedMessage ?: "Export failed") }
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("CSV") }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            placeholder = { Text(strings.searchPlaceholder) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Spacer(Modifier.height(8.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(filtered, key = { it.id }) { op ->
                GlassCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(op.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${op.recordDate} • ${op.providerOrSupplier}", style = MaterialTheme.typography.bodyMedium, color = EmeraldPrimary)
                            Text("Amount: ${BangladeshClock.formatCurrency(op.totalAmount)} | Qty: ${op.quantity} | Hours/Meter: ${op.meterOrHours} | Bal: ${op.remainingBalance}", style = MaterialTheme.typography.bodyMedium)
                            if (op.description.isNotBlank()) Text(op.description, style = MaterialTheme.typography.labelMedium, color = MutedText)
                        }
                        Row {
                            IconButton(onClick = { editing = op }) { Icon(Icons.Filled.Edit, contentDescription = strings.edit) }
                            IconButton(onClick = { deletingId = op.id }) { Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = RoseDanger) }
                        }
                    }
                }
            }
        }
    }

    editing?.let { current ->
        OperationEditorDialog(
            initial = current,
            strings = strings,
            onDismiss = { editing = null },
            onSave = { updated ->
                viewModel.saveOperation(updated, strings.successSaved)
                editing = null
            }
        )
    }

    deletingId?.let { id ->
        ConfirmDeleteDialog(
            title = strings.confirmDeleteTitle,
            message = strings.confirmDeleteMessage,
            confirmText = strings.confirm,
            cancelText = strings.cancel,
            onConfirm = {
                viewModel.deleteOperation(id, strings.successDeleted)
                deletingId = null
            },
            onDismiss = { deletingId = null }
        )
    }
}

@Composable
private fun OperationEditorDialog(
    initial: OperationRecord,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSave: (OperationRecord) -> Unit
) {
    var title by remember { mutableStateOf(initial.title) }
    var description by remember { mutableStateOf(initial.description) }
    var supplier by remember { mutableStateOf(initial.providerOrSupplier) }
    var qty by remember { mutableStateOf(initial.quantity.toString()) }
    var total by remember { mutableStateOf(initial.totalAmount.toLong().toString()) }
    var meterHours by remember { mutableStateOf(initial.meterOrHours.toString()) }
    var remaining by remember { mutableStateOf(initial.remainingBalance.toString()) }
    var date by remember { mutableStateOf(initial.recordDate) }
    var status by remember { mutableStateOf(initial.status) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(initial.moduleType) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title*") })
                OutlinedTextField(value = supplier, onValueChange = { supplier = it }, label = { Text("Supplier / Provider") })
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description / Notes") })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Quantity") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = total, onValueChange = { total = it }, label = { Text("Amount (৳)") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = meterHours, onValueChange = { meterHours = it }, label = { Text("Meter / Hours") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = remaining, onValueChange = { remaining = it }, label = { Text("Remaining Bal.") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Date") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = status, onValueChange = { status = it }, label = { Text("Status") }, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.isNotBlank()) {
                    onSave(
                        initial.copy(
                            title = title,
                            description = description,
                            providerOrSupplier = supplier,
                            quantity = qty.toDoubleOrNull() ?: 0.0,
                            totalAmount = total.toDoubleOrNull() ?: 0.0,
                            meterOrHours = meterHours.toDoubleOrNull() ?: 0.0,
                            remainingBalance = remaining.toDoubleOrNull() ?: 0.0,
                            recordDate = date,
                            status = status,
                            sampleData = false
                        )
                    )
                }
            }) { Text(strings.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}
