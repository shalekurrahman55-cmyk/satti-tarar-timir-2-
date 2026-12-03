package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import java.util.Calendar

@Composable
fun StaffAndSalaryScreen(
    viewModel: BuildingViewModel,
    strings: AppStrings,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val staffState by viewModel.staffState.collectAsState()
    val salaryState by viewModel.salariesState.collectAsState()
    val staffList = (staffState as? UiState.Success)?.data ?: emptyList()
    val salaryList = (salaryState as? UiState.Success)?.data ?: emptyList()

    var tab by remember { mutableIntStateOf(0) }
    var editingStaff by remember { mutableStateOf<StaffMember?>(null) }
    var editingSalary by remember { mutableStateOf<SalaryRecord?>(null) }
    var deletingStaffId by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Staff Directory") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Salary Sheets & Slips") })
        }
        Spacer(Modifier.height(10.dp))

        if (tab == 0) {
            Button(
                onClick = { editingStaff = StaffMember(joiningDate = BangladeshClock.now().isoDate) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.PersonAdd, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(strings.add)
            }
            Spacer(Modifier.height(8.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(staffList, key = { it.id }) { st ->
                    GlassCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(st.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("${st.designation} • ${st.employmentStatus}", style = MaterialTheme.typography.bodyMedium, color = EmeraldPrimary)
                                Text("Mobile: ${st.mobile} | Salary: ${BangladeshClock.formatCurrency(st.monthlySalary)}", style = MaterialTheme.typography.bodyMedium)
                            }
                            Row {
                                IconButton(onClick = { editingStaff = st }) { Icon(Icons.Filled.Edit, contentDescription = strings.edit) }
                                IconButton(onClick = { deletingStaffId = st.id }) { Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = RoseDanger) }
                            }
                        }
                    }
                }
            }
        } else {
            Button(
                onClick = {
                    val first = staffList.firstOrNull()
                    editingSalary = SalaryRecord(
                        staffId = first?.id ?: "",
                        staffName = first?.fullName ?: "",
                        monthKey = BangladeshClock.now().monthKey,
                        baseSalary = first?.monthlySalary ?: 0.0
                    )
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.Payments, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(strings.add)
            }
            Spacer(Modifier.height(8.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(salaryList, key = { it.id }) { sal ->
                    GlassCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text("${sal.staffName} (${sal.monthKey})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Present: ${sal.presentDays}d | Absent: ${sal.absentDays}d", style = MaterialTheme.typography.bodyMedium)
                                Text("Base: ${BangladeshClock.formatCurrency(sal.baseSalary)} + Bonus: ${BangladeshClock.formatCurrency(sal.bonusAmount)} - Adv: ${BangladeshClock.formatCurrency(sal.advanceAmount)}", style = MaterialTheme.typography.labelMedium)
                                Text("Net: ${BangladeshClock.formatCurrency(sal.netSalary)} (${sal.paymentStatus})", style = MaterialTheme.typography.titleMedium, color = DeepTealBrand)
                            }
                            IconButton(onClick = { editingSalary = sal }) { Icon(Icons.Filled.Edit, contentDescription = strings.edit) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                ExportManager.exportTextReportToPdf(
                                    context, "salary_slip_${sal.monthKey}_${sal.staffId}",
                                    "Staff Salary Slip — ${sal.staffName}", "Month: ${sal.monthKey}",
                                    ExportManager.buildSalarySlipLines(sal)
                                ).onSuccess { f -> ExportManager.shareFile(context, f, "application/pdf", strings.exportPdf) }
                                    .onFailure { onShowMessage(it.localizedMessage ?: "PDF failed") }
                            }) { Text("PDF Slip") }
                            OutlinedButton(onClick = {
                                ExportManager.exportTextReportToPdf(
                                    context, "salary_print_${sal.monthKey}_${sal.staffId}",
                                    "Staff Salary Slip — ${sal.staffName}", "Month: ${sal.monthKey}",
                                    ExportManager.buildSalarySlipLines(sal)
                                ).onSuccess { f -> ExportManager.printPdfFile(context, f, "Salary_${sal.monthKey}") }
                            }) { Text(strings.printDoc) }
                        }
                    }
                }
            }
        }
    }

    editingStaff?.let { st ->
        var name by remember { mutableStateOf(st.fullName) }
        var mobile by remember { mutableStateOf(st.mobile) }
        var designation by remember { mutableStateOf(st.designation) }
        var salary by remember { mutableStateOf(st.monthlySalary.toLong().toString()) }
        var status by remember { mutableStateOf(st.employmentStatus) }
        var address by remember { mutableStateOf(st.permanentAddress) }

        AlertDialog(
            onDismissRequest = { editingStaff = null },
            title = { Text("Staff Member") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name*") })
                    OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text("Mobile*") })
                    OutlinedTextField(value = designation, onValueChange = { designation = it }, label = { Text("Designation*") })
                    OutlinedTextField(value = salary, onValueChange = { salary = it }, label = { Text("Monthly Salary (৳)") })
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") })
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        EmploymentStatus.entries.forEach { s ->
                            FilterChip(selected = status == s.name, onClick = { status = s.name }, label = { Text(s.name) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank() && mobile.isNotBlank() && designation.isNotBlank()) {
                        viewModel.saveStaff(
                            st.copy(
                                fullName = name, mobile = mobile, designation = designation,
                                monthlySalary = salary.toDoubleOrNull() ?: 0.0,
                                employmentStatus = status, permanentAddress = address, sampleData = false
                            ),
                            strings.successSaved
                        )
                        editingStaff = null
                    }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { editingStaff = null }) { Text(strings.cancel) } }
        )
    }

    editingSalary?.let { sal ->
        var staffName by remember { mutableStateOf(sal.staffName) }
        var monthKey by remember { mutableStateOf(sal.monthKey) }
        var present by remember { mutableStateOf(sal.presentDays.toString()) }
        var absent by remember { mutableStateOf(sal.absentDays.toString()) }
        var base by remember { mutableStateOf(sal.baseSalary.toLong().toString()) }
        var adv by remember { mutableStateOf(sal.advanceAmount.toLong().toString()) }
        var bonus by remember { mutableStateOf(sal.bonusAmount.toLong().toString()) }
        var payStatus by remember { mutableStateOf(sal.paymentStatus) }

        AlertDialog(
            onDismissRequest = { editingSalary = null },
            title = { Text("Salary Sheet") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = staffName, onValueChange = { staffName = it }, label = { Text("Staff Name*") })
                    OutlinedTextField(value = monthKey, onValueChange = { monthKey = it }, label = { Text("Month (YYYY-MM)") })
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = present, onValueChange = { present = it }, label = { Text("Present") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = absent, onValueChange = { absent = it }, label = { Text("Absent") }, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = base, onValueChange = { base = it }, label = { Text("Base Salary") })
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = adv, onValueChange = { adv = it }, label = { Text("Advance") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = bonus, onValueChange = { bonus = it }, label = { Text("Bonus") }, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PaymentStatus.entries.forEach { p ->
                            FilterChip(selected = payStatus == p.name, onClick = { payStatus = p.name }, label = { Text(p.name) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (staffName.isNotBlank()) {
                        viewModel.saveSalary(
                            sal.copy(
                                staffId = sal.staffId.ifBlank { staffName.lowercase().replace(" ", "_") },
                                staffName = staffName, monthKey = monthKey,
                                presentDays = present.toLongOrNull() ?: 26L,
                                absentDays = absent.toLongOrNull() ?: 0L,
                                baseSalary = base.toDoubleOrNull() ?: 0.0,
                                advanceAmount = adv.toDoubleOrNull() ?: 0.0,
                                bonusAmount = bonus.toDoubleOrNull() ?: 0.0,
                                paymentStatus = payStatus,
                                paymentDate = if (payStatus == PaymentStatus.PAID.name) BangladeshClock.now().isoDate else "",
                                sampleData = false
                            ),
                            strings.successSaved
                        )
                        editingSalary = null
                    }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { editingSalary = null }) { Text(strings.cancel) } }
        )
    }

    deletingStaffId?.let { id ->
        ConfirmDeleteDialog(
            strings.confirmDeleteTitle, strings.confirmDeleteMessage, strings.confirm, strings.cancel,
            onConfirm = { viewModel.deleteStaff(id, strings.successDeleted); deletingStaffId = null },
            onDismiss = { deletingStaffId = null }
        )
    }
}

@Composable
fun AdminComplaintsScreen(
    viewModel: BuildingViewModel,
    strings: AppStrings
) {
    val state by viewModel.complaintsState.collectAsState()
    val list = (state as? UiState.Success)?.data ?: emptyList()

    var searchFloor by remember { mutableStateOf("") }
    var filterStatus by remember { mutableStateOf("ALL") }
    var managing by remember { mutableStateOf<ComplaintRecord?>(null) }

    val filtered = list.filter { c ->
        val mSearch = searchFloor.isBlank() || c.floorId.contains(searchFloor, true) || c.apartmentNo.contains(searchFloor, true) || c.title.contains(searchFloor, true)
        val mStatus = filterStatus == "ALL" || c.status == filterStatus
        mSearch && mStatus
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = searchFloor,
            onValueChange = { searchFloor = it },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            placeholder = { Text(strings.searchPlaceholder) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Spacer(Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { FilterChip(selected = filterStatus == "ALL", onClick = { filterStatus = "ALL" }, label = { Text(strings.filterAll) }) }
            items(ComplaintStatus.entries) { st ->
                FilterChip(selected = filterStatus == st.name, onClick = { filterStatus = st.name }, label = { Text(st.name) })
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(filtered, key = { it.id }) { comp ->
                GlassCard(onClick = { managing = comp }) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text("${comp.title} (${comp.recordType})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${comp.residentName} • ${comp.apartmentNo} • ${comp.submissionDate}", style = MaterialTheme.typography.bodyMedium, color = EmeraldPrimary)
                            Text(comp.description, style = MaterialTheme.typography.bodyMedium)
                            if (comp.adminResponse.isNotBlank()) {
                                Text("Response: ${comp.adminResponse}", style = MaterialTheme.typography.labelMedium, color = DeepTealBrand)
                            }
                        }
                        AssistChip(onClick = { managing = comp }, label = { Text(comp.status) })
                    }
                }
            }
        }
    }

    managing?.let { comp ->
        var status by remember { mutableStateOf(ComplaintStatus.fromRaw(comp.status)) }
        var staff by remember { mutableStateOf(comp.assignedStaff) }
        var response by remember { mutableStateOf(comp.adminResponse) }
        var resDate by remember { mutableStateOf(comp.resolutionDate.ifBlank { BangladeshClock.now().isoDate }) }
        var publishNotice by remember { mutableStateOf(comp.publishedAsNotice) }

        AlertDialog(
            onDismissRequest = { managing = null },
            title = { Text(comp.title) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${comp.residentName} (${comp.mobile}) • ${comp.apartmentNo}", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ComplaintStatus.entries) { st ->
                            FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.name) })
                        }
                    }
                    OutlinedTextField(value = staff, onValueChange = { staff = it }, label = { Text("Assigned Staff") })
                    OutlinedTextField(value = response, onValueChange = { response = it }, label = { Text("Admin Response") }, minLines = 2)
                    OutlinedTextField(value = resDate, onValueChange = { resDate = it }, label = { Text("Resolution Date") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = publishNotice, onCheckedChange = { publishNotice = it })
                        Text("Publish as Public Announcement", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateComplaintAdmin(
                        id = comp.id,
                        status = status,
                        staff = staff,
                        response = response,
                        resolutionDate = resDate,
                        publishAsNotice = publishNotice,
                        complaintTitle = comp.title,
                        successMsg = strings.successSaved
                    )
                    managing = null
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { managing = null }) { Text(strings.cancel) } }
        )
    }
}

@Composable
fun CalendarAndClockScreen(
    viewModel: BuildingViewModel,
    strings: AppStrings,
    language: AppLanguage
) {
    val announcementsState by viewModel.announcementsState.collectAsState()
    val events = ((announcementsState as? UiState.Success)?.data ?: emptyList())
    val bstNow = remember { BangladeshClock.now() }
    var selectedDay by remember { mutableIntStateOf(bstNow.dayOfMonth) }
    var showAddEvent by remember { mutableStateOf(false) }

    val cal = remember {
        Calendar.getInstance(BangladeshClock.bstTimeZone).apply {
            set(Calendar.DAY_OF_MONTH, 1)
        }
    }
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstDayOffset = (cal.get(Calendar.DAY_OF_WEEK) - 1) // 0=Sun..6=Sat

    val selectedIso = String.format("%04d-%02d-%02d", bstNow.year, bstNow.monthIndexZeroBased + 1, selectedDay)
    val dayEvents = events.filter { it.eventDate == selectedIso }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { BangladeshDigitalClockCard(strings = strings, language = language) }

        item {
            GlassCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (language == AppLanguage.BN) bstNow.monthYearBn else bstNow.monthYearEn,
                        style = MaterialTheme.typography.titleLarge,
                        color = DeepTealBrand
                    )
                    FilledTonalButton(onClick = { showAddEvent = true }) {
                        Icon(Icons.Filled.Event, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.add)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                        Text(d, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, color = MutedText)
                    }
                }
                Spacer(Modifier.height(6.dp))
                val totalCells = firstDayOffset + daysInMonth
                val rows = (totalCells + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (r in 0 until rows) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            for (c in 0 until 7) {
                                val dayNum = r * 7 + c - firstDayOffset + 1
                                if (dayNum in 1..daysInMonth) {
                                    val dayIso = String.format("%04d-%02d-%02d", bstNow.year, bstNow.monthIndexZeroBased + 1, dayNum)
                                    val hasEvent = events.any { it.eventDate == dayIso }
                                    val isSel = dayNum == selectedDay
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp)
                                            .clip(CircleShape)
                                            .background(if (isSel) SkyBluePrimary else if (hasEvent) EmeraldSoft else androidx.compose.ui.graphics.Color.Transparent)
                                            .clickable { selectedDay = dayNum },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (language == AppLanguage.BN) BangladeshClock.toBanglaDigits(dayNum.toString()) else dayNum.toString(),
                                            color = if (isSel) CrispWhite else InkBlack,
                                            fontWeight = if (hasEvent || isSel) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                } else {
                                    Spacer(Modifier.weight(1f).height(40.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = if (language == AppLanguage.BN) "নির্বাচিত তারিখের সময়সূচী ($selectedIso)" else "Events for $selectedIso",
                style = MaterialTheme.typography.titleMedium
            )
        }
        if (dayEvents.isEmpty()) {
            item { Text(strings.noRecordsFound, style = MaterialTheme.typography.bodyMedium, color = MutedText) }
        } else {
            items(dayEvents, key = { it.id }) { ev ->
                GlassCard {
                    Text(if (language == AppLanguage.BN) ev.titleBn else ev.title, style = MaterialTheme.typography.titleMedium, color = DeepTealBrand)
                    Text(if (language == AppLanguage.BN) ev.bodyBn else ev.body, style = MaterialTheme.typography.bodyMedium)
                    Text("${ev.category} • ${ev.audience}", style = MaterialTheme.typography.labelMedium, color = EmeraldPrimary)
                }
            }
        }
    }

    if (showAddEvent) {
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Maintenance") }
        AlertDialog(
            onDismissRequest = { showAddEvent = false },
            title = { Text("Add Event ($selectedIso)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Event Title*") })
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Details*") })
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category (Meeting/Billing/Maintenance)") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank() && body.isNotBlank()) {
                        viewModel.saveAnnouncement(
                            AnnouncementItem(
                                title = title, titleBn = title, body = body, bodyBn = body,
                                category = category, audience = NoticeAudience.RESIDENTS.name,
                                eventDate = selectedIso, calendarEvent = true
                            ),
                            strings.successSaved
                        )
                        showAddEvent = false
                    }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showAddEvent = false }) { Text(strings.cancel) } }
        )
    }
}

@Composable
fun ReportsAndExportsScreen(
    viewModel: BuildingViewModel,
    strings: AppStrings,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val bills = (viewModel.billsState.collectAsState().value as? UiState.Success)?.data ?: emptyList()
    val ops = (viewModel.operationsState.collectAsState().value as? UiState.Success)?.data ?: emptyList()
    val salaries = (viewModel.salariesState.collectAsState().value as? UiState.Success)?.data ?: emptyList()
    var filterMonth by remember { mutableStateOf("") }

    val reportTypes = listOf(
        "1. Monthly Income Report",
        "2. Monthly Expense Report",
        "3. Rent Collection Report",
        "4. Service Charge Report",
        "5. Gas Consumption Report",
        "6. Electricity Consumption Report",
        "7. Water Expense Report",
        "8. Generator Fuel Report",
        "9. Lift Maintenance Report",
        "10. Staff Salary Report",
        "11. Outstanding Payment Report",
        "12. Apartment-wise Billing Report",
        "13. Yearly Financial Summary"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = filterMonth,
                onValueChange = { filterMonth = it },
                label = { Text("Filter Month (e.g. 2026-12 or blank for all)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }
        items(reportTypes) { reportName ->
            GlassCard {
                Text(reportName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                val matchingBills = if (filterMonth.isBlank()) bills else bills.filter { it.monthKey == filterMonth }
                val matchingOps = if (filterMonth.isBlank()) ops else ops.filter { it.recordDate.startsWith(filterMonth) }
                val matchingSal = if (filterMonth.isBlank()) salaries else salaries.filter { it.monthKey == filterMonth }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        val lines = buildReportLines(reportName, matchingBills, matchingOps, matchingSal)
                        ExportManager.exportTextReportToPdf(
                            context, reportName.take(16).replace(" ", "_").replace(".", ""),
                            reportName, "Period: ${filterMonth.ifBlank { "All Time" }} | Currency: BDT (৳)", lines
                        ).onSuccess { f -> ExportManager.shareFile(context, f, "application/pdf", strings.exportPdf) }
                            .onFailure { onShowMessage(it.localizedMessage ?: "PDF failed") }
                    }) { Text(strings.exportPdf) }

                    OutlinedButton(onClick = {
                        val lines = buildReportLines(reportName, matchingBills, matchingOps, matchingSal)
                        ExportManager.exportCsv(
                            context, reportName.take(16).replace(" ", "_").replace(".", ""),
                            listOf("Report", "Detail"),
                            lines.map { listOf(reportName, it) }
                        ).onSuccess { f -> ExportManager.shareFile(context, f, "text/csv", strings.exportCsv) }
                            .onFailure { onShowMessage(it.localizedMessage ?: "CSV failed") }
                    }) { Text(strings.exportCsv) }

                    OutlinedButton(onClick = {
                        val lines = buildReportLines(reportName, matchingBills, matchingOps, matchingSal)
                        ExportManager.exportTextReportToPdf(
                            context, "print_report", reportName, "Period: ${filterMonth.ifBlank { "All" }}", lines
                        ).onSuccess { f -> ExportManager.printPdfFile(context, f, reportName) }
                    }) { Text(strings.printDoc) }
                }
            }
        }
    }
}

private fun buildReportLines(
    reportName: String,
    bills: List<MonthlyBill>,
    ops: List<OperationRecord>,
    salaries: List<SalaryRecord>
): List<String> = when {
    reportName.contains("Income") || reportName.contains("Rent") || reportName.contains("Service") || reportName.contains("Apartment") || reportName.contains("Outstanding") -> {
        val header = listOf("Total Paid: BDT ${bills.sumOf { it.paidAmount }.toLong()} | Total Outstanding: BDT ${bills.sumOf { it.outstandingAmount }.toLong()}")
        header + bills.map { "${it.monthKey} | ${it.apartmentNo} | Rent ${it.rentAmount.toLong()} | Service ${it.serviceCharge.toLong()} | Total ${it.totalBill.toLong()} | Paid ${it.paidAmount.toLong()} | Due ${it.outstandingAmount.toLong()} (${it.paymentStatus})" }
    }
    reportName.contains("Gas Consumption") ->
        bills.map { "${it.monthKey} | ${it.apartmentNo} | Meter ${it.gasMeterNo} | Used ${it.gasConsumption} | Bill BDT ${it.gasBill.toLong()}" }
    reportName.contains("Electricity") ->
        bills.map { "${it.monthKey} | ${it.apartmentNo} | DESCO ${it.elecMeterNo} | Used ${it.elecConsumption} kWh | Bill BDT ${it.elecBill.toLong()}" }
    reportName.contains("Salary") ->
        salaries.map { "${it.monthKey} | ${it.staffName} | Present ${it.presentDays}d | Net BDT ${it.netSalary.toLong()} | ${it.paymentStatus}" }
    reportName.contains("Generator") ->
        ops.filter { it.moduleType == OperationModuleType.GENERATOR.name }.map { "${it.recordDate} | ${it.title} | Qty ${it.quantity} | BDT ${it.totalAmount.toLong()}" }
    reportName.contains("Lift") ->
        ops.filter { it.moduleType == OperationModuleType.LIFT.name }.map { "${it.recordDate} | ${it.title} | BDT ${it.totalAmount.toLong()}" }
    reportName.contains("Water") ->
        ops.filter { it.moduleType == OperationModuleType.WATER.name }.map { "${it.recordDate} | ${it.title} | BDT ${it.totalAmount.toLong()}" }
    else -> listOf(
        "Total Collected Income: BDT ${bills.sumOf { it.paidAmount }.toLong()}",
        "Total Outstanding Bills: BDT ${bills.sumOf { it.outstandingAmount }.toLong()}",
        "Total Operations Expense: BDT ${ops.sumOf { it.totalAmount }.toLong()}",
        "Total Staff Salaries: BDT ${salaries.sumOf { it.netSalary }.toLong()}"
    )
}

@Composable
fun SettingsAndSecurityScreen(
    viewModel: BuildingViewModel,
    strings: AppStrings,
    language: AppLanguage,
    isDarkTheme: Boolean,
    activeRole: UserRole,
    currentUserEmail: String = "",
    onToggleLanguage: () -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onOpenAdminDashboard: () -> Unit = {},
    onSwitchAdminAccount: () -> Unit = {},
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settingsState.collectAsState()
    val usersState by viewModel.allUsersState.collectAsState()
    val adminInvitesState by viewModel.adminInvitesState.collectAsState()
    val announcementsState by viewModel.announcementsState.collectAsState()
    val auditState by viewModel.auditLogsState.collectAsState()

    var nameBn by remember(settings) { mutableStateOf(settings.buildingNameBn) }
    var nameEn by remember(settings) { mutableStateOf(settings.buildingNameEn) }
    var descBn by remember(settings) { mutableStateOf(settings.descriptionBn) }
    var descEn by remember(settings) { mutableStateOf(settings.descriptionEn) }
    var address by remember(settings) { mutableStateOf(settings.address) }
    var mapsUrl by remember(settings) { mutableStateOf(settings.googleMapsUrl) }
    var pubPhone by remember(settings) { mutableStateOf(settings.publicPhone) }
    var emPhone by remember(settings) { mutableStateOf(settings.emergencyPhone) }
    var showPhotos by remember(settings) { mutableStateOf(settings.showPhotosPublic) }
    var showFacilities by remember(settings) { mutableStateOf(settings.showFacilitiesPublic) }
    var showNotices by remember(settings) { mutableStateOf(settings.showNoticesPublic) }
    var showMap by remember(settings) { mutableStateOf(settings.showMapPublic) }
    var showQr by remember(settings) { mutableStateOf(settings.showQrPublic) }

    var inviteEmail by remember { mutableStateOf("") }
    var inviteRole by remember { mutableStateOf(UserRole.SUPER_ADMIN) }
    var showNewNotice by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard {
                Text(strings.settings, style = MaterialTheme.typography.titleLarge, color = DeepTealBrand)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(strings.languageLabel)
                    FilledTonalButton(onClick = onToggleLanguage) { Text(language.label) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(strings.darkThemeLabel)
                    Switch(checked = isDarkTheme, onCheckedChange = onToggleDarkTheme)
                }
            }
        }

        // Admin Panel Access & Gmail Switch / Pre-Authorization Card (always shown in Settings)
        item {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = DeepTealBrand)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (language == AppLanguage.BN) {
                            "অ্যাডমিন প্যানেল ও জিমেইল অ্যাক্সেস"
                        } else {
                            "Admin Panel & Gmail Access"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = DeepTealBrand
                    )
                }
                Spacer(Modifier.height(6.dp))
                if (currentUserEmail.isNotBlank()) {
                    Text(
                        text = "${strings.signedInAs} $currentUserEmail",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                val roleDisplay = when (activeRole) {
                    UserRole.SUPER_ADMIN -> strings.roleSuperAdmin
                    UserRole.MANAGER -> strings.roleManager
                    UserRole.RESIDENT -> strings.roleResident
                }
                Text(
                    text = "Role: $roleDisplay",
                    style = MaterialTheme.typography.labelLarge,
                    color = EmeraldPrimary
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (activeRole == UserRole.SUPER_ADMIN || activeRole == UserRole.MANAGER) {
                        Button(
                            onClick = onOpenAdminDashboard,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("settings_open_admin_dashboard_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = DeepTealBrand)
                        ) {
                            Icon(Icons.Filled.Dashboard, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.adminPanel, maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = onSwitchAdminAccount,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("settings_switch_gmail_btn")
                    ) {
                        Icon(Icons.Filled.SwitchAccount, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (language == AppLanguage.BN) "অন্য Gmail লগইন" else "Switch Gmail",
                            maxLines = 1
                        )
                    }
                }

                if (activeRole == UserRole.SUPER_ADMIN) {
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (language == AppLanguage.BN) {
                            "নতুন অ্যাডমিন Gmail যোগ বা পরিবর্তন করুন"
                        } else {
                            "Add / Authorize Admin Gmail"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (language == AppLanguage.BN) {
                            "অ্যাডমিন পরিবর্তন হলে নতুন Gmail এখানে যোগ করুন। ঐ Gmail দিয়ে সাইন-ইন করলেই সরাসরি অ্যাডমিন প্যানেল চালু হবে।"
                        } else {
                            "Add any Gmail below so a new Admin or Manager can sign in directly to the Admin Panel."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedText
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = inviteEmail,
                        onValueChange = { inviteEmail = it },
                        label = {
                            Text(
                                if (language == AppLanguage.BN) "নতুন অ্যাডমিন Gmail ঠিকানা" else "New Admin Gmail Address"
                            )
                        },
                        placeholder = { Text("example@gmail.com") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("invite_admin_email_input")
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = inviteRole == UserRole.SUPER_ADMIN,
                            onClick = { inviteRole = UserRole.SUPER_ADMIN },
                            label = { Text(strings.roleSuperAdmin) }
                        )
                        FilterChip(
                            selected = inviteRole == UserRole.MANAGER,
                            onClick = { inviteRole = UserRole.MANAGER },
                            label = { Text(strings.roleManager) }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (inviteEmail.isBlank()) {
                                    onShowMessage(strings.requiredFieldError)
                                } else {
                                    viewModel.inviteAdminByEmail(inviteEmail, inviteRole, strings.successSaved)
                                    inviteEmail = ""
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("invite_admin_submit_btn")
                        ) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (language == AppLanguage.BN) "অ্যাডমিন Gmail সেভ" else "Authorize Gmail",
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = { viewModel.syncAdminAccess(strings.successSaved) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (language == AppLanguage.BN) "সিঙ্ক" else "Sync")
                        }
                    }

                    val invites = (adminInvitesState as? UiState.Success)?.data ?: emptyList()
                    if (invites.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (language == AppLanguage.BN) "অনুমোদিত অ্যাডমিন Gmail তালিকা" else "Authorized Admin Gmails",
                            style = MaterialTheme.typography.labelLarge,
                            color = DeepTealBrand
                        )
                        invites.forEach { inv ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(inv.email, fontWeight = FontWeight.SemiBold)
                                    Text(inv.role, style = MaterialTheme.typography.labelMedium, color = EmeraldPrimary)
                                }
                                IconButton(
                                    onClick = { viewModel.deleteAdminInvite(inv.id, strings.successDeleted) }
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = RoseDanger)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (activeRole == UserRole.SUPER_ADMIN || activeRole == UserRole.MANAGER) {
            item {
                GlassCard {
                    Text(strings.buildingInfo, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = nameBn, onValueChange = { nameBn = it }, label = { Text("Building Name (বাংলা)") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = nameEn, onValueChange = { nameEn = it }, label = { Text("Building Name (English)") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Full Address / সম্পূর্ণ ঠিকানা") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = descBn, onValueChange = { descBn = it }, label = { Text("Description (বাংলা)") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = descEn, onValueChange = { descEn = it }, label = { Text("Description (English)") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = mapsUrl, onValueChange = { mapsUrl = it }, label = { Text("Google Maps URL") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = pubPhone, onValueChange = { pubPhone = it }, label = { Text(strings.publicContact) }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = emPhone, onValueChange = { emPhone = it }, label = { Text(strings.emergencyContact) }, modifier = Modifier.fillMaxWidth())

                    Spacer(Modifier.height(8.dp))
                    Text(strings.publicVisibilitySettings, style = MaterialTheme.typography.titleMedium)
                    VisibilitySwitchRow("Show Building Photos Publicly", showPhotos) { showPhotos = it }
                    VisibilitySwitchRow("Show Facilities Publicly", showFacilities) { showFacilities = it }
                    VisibilitySwitchRow("Show Public Notices", showNotices) { showNotices = it }
                    VisibilitySwitchRow("Show Google Maps Link", showMap) { showMap = it }
                    VisibilitySwitchRow("Show QR Code Publicly", showQr) { showQr = it }

                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            viewModel.saveBuildingSettings(
                                settings.copy(
                                    buildingNameBn = nameBn, buildingNameEn = nameEn,
                                    descriptionBn = descBn, descriptionEn = descEn,
                                    address = address, googleMapsUrl = mapsUrl,
                                    publicPhone = pubPhone, emergencyPhone = emPhone,
                                    showPhotosPublic = showPhotos, showFacilitiesPublic = showFacilities,
                                    showNoticesPublic = showNotices, showMapPublic = showMap, showQrPublic = showQr
                                ),
                                strings.successSaved
                            )
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text(strings.save) }
                }
            }

            // Notices Manager
            item {
                GlassCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(strings.notices, style = MaterialTheme.typography.titleLarge)
                        Button(onClick = { showNewNotice = true }) { Text(strings.add) }
                    }
                    val notices = (announcementsState as? UiState.Success)?.data ?: emptyList()
                    notices.take(6).forEach { n ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(if (language == AppLanguage.BN) n.titleBn else n.title, fontWeight = FontWeight.SemiBold)
                                Text("${n.audience} • ${n.eventDate}", style = MaterialTheme.typography.labelMedium, color = MutedText)
                            }
                            IconButton(onClick = { viewModel.deleteAnnouncement(n.id, strings.successDeleted) }) {
                                Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = RoseDanger)
                            }
                        }
                    }
                }
            }

            // User & Role Management (Super Admin Only)
            if (activeRole == UserRole.SUPER_ADMIN) {
            item {
                GlassCard {
                    Text(strings.userRoleManagement, style = MaterialTheme.typography.titleLarge)
                    val users = (usersState as? UiState.Success)?.data ?: emptyList()
                    if (users.isEmpty()) {
                        Text(strings.noRecordsFound, style = MaterialTheme.typography.bodyMedium)
                    } else {
                        users.forEach { u ->
                            val isProtectedSuperAdmin = u.email.equals(SampleBuildingDefaults.BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
                            Spacer(Modifier.height(8.dp))
                            Text("${u.displayName} (${u.email})", fontWeight = FontWeight.SemiBold)
                            Text("Role: ${u.role} | Apt: ${u.assignedApartmentId.ifBlank { "-" }}", style = MaterialTheme.typography.labelMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                UserRole.entries.forEach { r ->
                                    FilterChip(
                                        selected = u.role == r.name,
                                        enabled = !isProtectedSuperAdmin || r == UserRole.SUPER_ADMIN,
                                        onClick = { viewModel.assignUserRole(u, r, u.assignedFloorId, u.assignedApartmentId, strings.successSaved) },
                                        label = { Text(r.name) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Backup Export & Audit Logs
            item {
                GlassCard {
                    Text(strings.auditLogs, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            val json = viewModel.buildBackupJson()
                            ExportManager.exportJsonBackup(context, "satti_tarar_timir_backup_${BangladeshClock.now().isoDate}", json)
                                .onSuccess { f -> ExportManager.shareFile(context, f, "application/json", strings.exportBackupJson) }
                                .onFailure { onShowMessage(it.localizedMessage ?: "Backup failed") }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Backup, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(strings.exportBackupJson)
                    }
                    Spacer(Modifier.height(8.dp))
                    val logs = (auditState as? UiState.Success)?.data ?: emptyList()
                    logs.take(10).forEach { log ->
                        Text("• [${log.action}] ${log.summary} (${log.actorEmail})", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.height(3.dp))
                    }
                }
            }
            }
        }
    }

    if (showNewNotice) {
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        var audience by remember { mutableStateOf(NoticeAudience.PUBLIC.name) }
        AlertDialog(
            onDismissRequest = { showNewNotice = false },
            title = { Text(strings.notices) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Notice Title*") })
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Notice Body*") }, minLines = 3)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NoticeAudience.entries.forEach { aud ->
                            FilterChip(selected = audience == aud.name, onClick = { audience = aud.name }, label = { Text(aud.name) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank() && body.isNotBlank()) {
                        viewModel.saveAnnouncement(
                            AnnouncementItem(
                                title = title, titleBn = title, body = body, bodyBn = body,
                                category = "Notice", audience = audience,
                                eventDate = BangladeshClock.now().isoDate, calendarEvent = false
                            ),
                            strings.successSaved
                        )
                        showNewNotice = false
                    }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showNewNotice = false }) { Text(strings.cancel) } }
        )
    }
}

@Composable
private fun VisibilitySwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
