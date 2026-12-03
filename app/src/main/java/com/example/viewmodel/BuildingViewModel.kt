package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BuildingRepository
import com.example.model.*
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class DashboardMetrics(
    val totalResidentialFloors: Int = 7,
    val totalApartments: Int = 7,
    val rentalApartments: Int = 2,
    val ownerOccupiedApartments: Int = 5,
    val totalResidents: Int = 0,
    val totalStaff: Int = 0,
    val monthlyIncome: Double = 0.0,
    val rentCollection: Double = 0.0,
    val serviceChargeCollection: Double = 0.0,
    val monthlyExpenses: Double = 0.0,
    val maintenanceExpenses: Double = 0.0,
    val generatorFuelExpenses: Double = 0.0,
    val outstandingPayments: Double = 0.0,
    val pendingComplaints: Int = 0
)

@OptIn(ExperimentalCoroutinesApi::class)
class BuildingViewModel(
    private val repository: BuildingRepository,
    val currentUserId: String,
    private val currentUserEmail: String
) : ViewModel() {

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private val _selectedMonthKey = MutableStateFlow(com.example.util.BangladeshClock.now().monthKey)
    val selectedMonthKey: StateFlow<String> = _selectedMonthKey.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile().onFailure { err ->
                Log.w(TAG, "Profile bootstrap warning: ${err.message}")
            }
        }
    }

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing user profile", firestoreError ?: error)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val activeRole: StateFlow<UserRole> = userProfile.map { profile ->
        val isBootstrapped = currentUserEmail.equals(SampleBuildingDefaults.BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
        when {
            isBootstrapped -> UserRole.SUPER_ADMIN
            profile != null -> UserRole.fromRaw(profile.role)
            else -> UserRole.RESIDENT
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        if (currentUserEmail.equals(SampleBuildingDefaults.BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true))
            UserRole.SUPER_ADMIN else UserRole.RESIDENT
    )

    private val isAdminOrManagerFlow: Flow<Boolean> = activeRole.map {
        it == UserRole.SUPER_ADMIN || it == UserRole.MANAGER
    }.distinctUntilChanged()

    val floorsState: StateFlow<UiState<List<BuildingFloor>>> = isAdminOrManagerFlow
        .flatMapLatest { isAdmin -> repository.observeFloors(currentUserId, isAdmin) }
        .toUiState("floors")

    val residentsState: StateFlow<UiState<List<ResidentRecord>>> = isAdminOrManagerFlow
        .flatMapLatest { isAdmin -> repository.observeResidents(currentUserId, isAdmin) }
        .toUiState("residents")

    val billsState: StateFlow<UiState<List<MonthlyBill>>> = isAdminOrManagerFlow
        .flatMapLatest { isAdmin -> repository.observeMonthlyBills(currentUserId, isAdmin) }
        .toUiState("monthly_bills")

    val complaintsState: StateFlow<UiState<List<ComplaintRecord>>> = isAdminOrManagerFlow
        .flatMapLatest { isAdmin -> repository.observeComplaints(currentUserId, isAdmin) }
        .toUiState("complaints")

    val announcementsState: StateFlow<UiState<List<AnnouncementItem>>> = isAdminOrManagerFlow
        .flatMapLatest { isAdmin -> repository.observeAnnouncements(currentUserId, isAdmin) }
        .toUiState("announcements")

    val operationsState: StateFlow<UiState<List<OperationRecord>>> = isAdminOrManagerFlow
        .flatMapLatest { isAdmin ->
            if (isAdmin) repository.observeOperations(currentUserId) else flowOf(emptyList())
        }
        .toUiState("operations_records")

    val staffState: StateFlow<UiState<List<StaffMember>>> = isAdminOrManagerFlow
        .flatMapLatest { isAdmin ->
            if (isAdmin) repository.observeStaff(currentUserId) else flowOf(emptyList())
        }
        .toUiState("staff")

    val salariesState: StateFlow<UiState<List<SalaryRecord>>> = isAdminOrManagerFlow
        .flatMapLatest { isAdmin ->
            if (isAdmin) repository.observeSalaries(currentUserId) else flowOf(emptyList())
        }
        .toUiState("salary_records")

    val allUsersState: StateFlow<UiState<List<UserProfile>>> = activeRole
        .map { it == UserRole.SUPER_ADMIN }
        .distinctUntilChanged()
        .flatMapLatest { isSuper ->
            if (isSuper) repository.observeAllUsers(currentUserId) else flowOf(emptyList())
        }
        .toUiState("users")

    val adminInvitesState: StateFlow<UiState<List<AdminInvite>>> = activeRole
        .map { it == UserRole.SUPER_ADMIN }
        .distinctUntilChanged()
        .flatMapLatest { isSuper ->
            if (isSuper) repository.observeAdminInvites(currentUserId) else flowOf(emptyList())
        }
        .toUiState("admin_invites")

    val auditLogsState: StateFlow<UiState<List<AuditLogEntry>>> = activeRole
        .map { it == UserRole.SUPER_ADMIN }
        .distinctUntilChanged()
        .flatMapLatest { isSuper ->
            if (isSuper) repository.observeAuditLogs(currentUserId) else flowOf(emptyList())
        }
        .toUiState("audit_logs")

    val settingsState: StateFlow<BuildingSettings> = repository.observeBuildingSettings(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(SampleBuildingDefaults.defaultSettings())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SampleBuildingDefaults.defaultSettings())

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        floorsState,
        residentsState,
        billsState,
        operationsState,
        staffState,
        salariesState,
        complaintsState,
        selectedMonthKey
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val floors = (values[0] as? UiState.Success<List<BuildingFloor>>)?.data ?: emptyList()
        @Suppress("UNCHECKED_CAST")
        val residents = (values[1] as? UiState.Success<List<ResidentRecord>>)?.data ?: emptyList()
        @Suppress("UNCHECKED_CAST")
        val bills = (values[2] as? UiState.Success<List<MonthlyBill>>)?.data ?: emptyList()
        @Suppress("UNCHECKED_CAST")
        val ops = (values[3] as? UiState.Success<List<OperationRecord>>)?.data ?: emptyList()
        @Suppress("UNCHECKED_CAST")
        val staff = (values[4] as? UiState.Success<List<StaffMember>>)?.data ?: emptyList()
        @Suppress("UNCHECKED_CAST")
        val salaries = (values[5] as? UiState.Success<List<SalaryRecord>>)?.data ?: emptyList()
        @Suppress("UNCHECKED_CAST")
        val complaints = (values[6] as? UiState.Success<List<ComplaintRecord>>)?.data ?: emptyList()
        val monthKey = values[7] as String

        val resFloors = floors.filter { it.floorNumber in 1L..7L }
        val rentalCount = resFloors.count { it.occupancyType == OccupancyType.RENTAL.name }
        val ownerCount = resFloors.count { it.occupancyType == OccupancyType.OWNER_OCCUPIED.name }

        val monthBills = bills.filter { it.monthKey == monthKey }
        val monthIncome = monthBills.sumOf { it.paidAmount }
        val rentColl = monthBills.sumOf { minOf(it.paidAmount, it.rentAmount) }
        val serviceColl = monthBills.sumOf { if (it.paidAmount > it.rentAmount) minOf(it.paidAmount - it.rentAmount, it.serviceCharge) else 0.0 }
        val outstanding = bills.sumOf { it.outstandingAmount }

        val monthOps = ops.filter { it.recordDate.startsWith(monthKey) }
        val monthSalaries = salaries.filter { it.monthKey == monthKey }.sumOf { it.netSalary }
        val opsSum = monthOps.sumOf { it.totalAmount }
        val genFuel = monthOps.filter { it.moduleType == OperationModuleType.GENERATOR.name }.sumOf { it.totalAmount }
        val maintExp = monthOps.filter {
            it.moduleType == OperationModuleType.LIFT.name ||
                it.moduleType == OperationModuleType.MAINTENANCE.name ||
                it.moduleType == OperationModuleType.WATER.name ||
                it.moduleType == OperationModuleType.CLEANING.name
        }.sumOf { it.totalAmount }

        val pendingComp = complaints.count {
            it.status == ComplaintStatus.SUBMITTED.name ||
                it.status == ComplaintStatus.PENDING.name ||
                it.status == ComplaintStatus.IN_PROGRESS.name
        }

        DashboardMetrics(
            totalResidentialFloors = resFloors.size.takeIf { it > 0 } ?: 7,
            totalApartments = resFloors.size.takeIf { it > 0 } ?: 7,
            rentalApartments = if (resFloors.isNotEmpty()) rentalCount else 2,
            ownerOccupiedApartments = if (resFloors.isNotEmpty()) ownerCount else 5,
            totalResidents = residents.count { it.status == ResidentStatus.ACTIVE.name },
            totalStaff = staff.count { it.employmentStatus == EmploymentStatus.ACTIVE.name },
            monthlyIncome = monthIncome,
            rentCollection = rentColl,
            serviceChargeCollection = serviceColl,
            monthlyExpenses = opsSum + monthSalaries,
            maintenanceExpenses = maintExp,
            generatorFuelExpenses = genFuel,
            outstandingPayments = outstanding,
            pendingComplaints = pendingComp
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DashboardMetrics())

    fun setSelectedMonth(monthKey: String) {
        _selectedMonthKey.value = monthKey
    }

    fun clearFeedback() {
        _feedback.value = null
    }

    private fun launchWrite(successMsg: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _busy.value = true
            val result = block()
            _busy.value = false
            result.onSuccess { _feedback.value = successMsg }
                .onFailure { _feedback.value = it.localizedMessage ?: "Operation failed" }
        }
    }

    fun seedSampleData(successMsg: String) = launchWrite(successMsg) {
        repository.seedInitialSampleData()
    }

    fun saveFloor(floor: BuildingFloor, successMsg: String) = launchWrite(successMsg) {
        repository.saveFloor(floor)
    }

    fun saveResident(resident: ResidentRecord, successMsg: String) = launchWrite(successMsg) {
        repository.saveResident(resident)
    }

    fun deleteResident(id: String, successMsg: String) = launchWrite(successMsg) {
        repository.deleteResident(id)
    }

    fun saveBill(bill: MonthlyBill, successMsg: String) = launchWrite(successMsg) {
        repository.saveMonthlyBill(bill)
    }

    fun deleteBill(id: String, successMsg: String) = launchWrite(successMsg) {
        repository.deleteMonthlyBill(id)
    }

    fun saveOperation(record: OperationRecord, successMsg: String) = launchWrite(successMsg) {
        repository.saveOperationRecord(record)
    }

    fun deleteOperation(id: String, successMsg: String) = launchWrite(successMsg) {
        repository.deleteOperationRecord(id)
    }

    fun saveStaff(staff: StaffMember, successMsg: String) = launchWrite(successMsg) {
        repository.saveStaffMember(staff)
    }

    fun deleteStaff(id: String, successMsg: String) = launchWrite(successMsg) {
        repository.deleteStaffMember(id)
    }

    fun saveSalary(salary: SalaryRecord, successMsg: String) = launchWrite(successMsg) {
        repository.saveSalaryRecord(salary)
    }

    fun submitComplaint(complaint: ComplaintRecord, successMsg: String) = launchWrite(successMsg) {
        repository.submitComplaintOrSuggestion(complaint)
    }

    fun updateComplaintAdmin(
        id: String,
        status: ComplaintStatus,
        staff: String,
        response: String,
        resolutionDate: String,
        publishAsNotice: Boolean,
        complaintTitle: String,
        successMsg: String
    ) = launchWrite(successMsg) {
        val res = repository.updateComplaintAdmin(id, status, staff, response, resolutionDate, publishAsNotice)
        if (res.isSuccess && publishAsNotice && response.isNotBlank()) {
            repository.saveAnnouncement(
                AnnouncementItem(
                    title = "Update: $complaintTitle",
                    titleBn = "আপডেট: $complaintTitle",
                    body = response,
                    bodyBn = response,
                    category = "Resident Notice",
                    audience = NoticeAudience.PUBLIC.name,
                    eventDate = com.example.util.BangladeshClock.now().isoDate,
                    calendarEvent = false
                )
            )
        }
        res
    }

    fun deleteComplaint(id: String, successMsg: String) = launchWrite(successMsg) {
        repository.deleteComplaint(id)
    }

    fun saveAnnouncement(item: AnnouncementItem, successMsg: String) = launchWrite(successMsg) {
        repository.saveAnnouncement(item)
    }

    fun deleteAnnouncement(id: String, successMsg: String) = launchWrite(successMsg) {
        repository.deleteAnnouncement(id)
    }

    fun saveBuildingSettings(settings: BuildingSettings, successMsg: String) = launchWrite(successMsg) {
        repository.saveBuildingSettings(settings)
    }

    fun updateOwnProfile(name: String, phone: String, language: String, successMsg: String) = launchWrite(successMsg) {
        repository.updateOwnProfile(currentUserId, name, phone, language)
    }

    fun assignUserRole(
        target: UserProfile,
        role: UserRole,
        floorId: String,
        aptId: String,
        successMsg: String
    ) = launchWrite(successMsg) {
        repository.assignUserRole(target, role, floorId, aptId)
    }

    fun inviteAdminByEmail(
        email: String,
        role: UserRole,
        successMsg: String
    ) = launchWrite(successMsg) {
        repository.inviteAdminByEmail(email, role)
    }

    fun deleteAdminInvite(
        inviteId: String,
        successMsg: String
    ) = launchWrite(successMsg) {
        repository.deleteAdminInvite(inviteId)
    }

    fun syncAdminAccess(successMsg: String) = launchWrite(successMsg) {
        repository.syncAdminUidsAcrossRecords()
    }

    fun buildBackupJson(): String {
        val floors = (floorsState.value as? UiState.Success)?.data ?: emptyList()
        val residents = (residentsState.value as? UiState.Success)?.data ?: emptyList()
        val bills = (billsState.value as? UiState.Success)?.data ?: emptyList()
        val ops = (operationsState.value as? UiState.Success)?.data ?: emptyList()
        val staff = (staffState.value as? UiState.Success)?.data ?: emptyList()
        val salaries = (salariesState.value as? UiState.Success)?.data ?: emptyList()
        val complaints = (complaintsState.value as? UiState.Success)?.data ?: emptyList()
        val announcements = (announcementsState.value as? UiState.Success)?.data ?: emptyList()
        return repository.buildBackupJson(floors, residents, bills, ops, staff, salaries, complaints, announcements)
    }

    companion object {
        private const val TAG = "BuildingVM"
    }
}
