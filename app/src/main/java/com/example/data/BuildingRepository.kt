package com.example.data

import android.content.Context
import com.example.R
import com.example.model.*
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

class BuildingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun currentEmail(): String = auth.currentUser?.email ?: ""

    private fun <T> observeListFlow(
        path: String,
        uid: String,
        flowBlock: () -> Flow<List<T>>
    ): Flow<List<T>> = flow {
        emitAll(
            flowBlock().catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val ex = firestoreError ?: (error as? Exception)
                if (ex != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(ex, OperationType.LIST, path)
                }
                throw error
            }
        )
    }

    // --- AUTH & USER ROLE BOOTSTRAP ---

    suspend fun ensureUserProfile(): Result<UserProfile> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not authenticated"))
        val email = auth.currentUser?.email ?: ""
        val emailVerified = auth.currentUser?.isEmailVerified == true
        val displayName = auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: email.substringBefore("@").ifBlank { "Resident" }
        val docRef = db.collection("users").document(uid)
        val adminRef = db.collection("admins").document(uid)
        return try {
            val isBootstrapped = email.equals(SampleBuildingDefaults.BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) && emailVerified
            val invitedRole: UserRole? = if (!isBootstrapped && emailVerified && email.isNotBlank()) {
                val inviteId = emailToInviteId(email)
                val inviteSnap = runCatching {
                    db.collection("admin_invites").document(inviteId).get().await()
                }.getOrNull()
                when (inviteSnap?.takeIf { it.exists() }?.getString("role")) {
                    UserRole.SUPER_ADMIN.name -> UserRole.SUPER_ADMIN
                    UserRole.MANAGER.name -> UserRole.MANAGER
                    else -> null
                }
            } else {
                null
            }
            val effectiveAdminRole: UserRole? = if (isBootstrapped) UserRole.SUPER_ADMIN else invitedRole

            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (existing != null) {
                    if (effectiveAdminRole != null) {
                        val perms = permissionsForRole(effectiveAdminRole)
                        if (existing.role != effectiveAdminRole.name) {
                            docRef.update(
                                mapOf(
                                    "role" to effectiveAdminRole.name,
                                    "permissions" to perms,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }
                        val adminSnap = runCatching { adminRef.get().await() }.getOrNull()
                        if (adminSnap == null || !adminSnap.exists() || adminSnap.getString("role") != effectiveAdminRole.name) {
                            adminRef.set(
                                mapOf(
                                    "userId" to uid,
                                    "email" to email,
                                    "role" to effectiveAdminRole.name,
                                    "permissions" to perms,
                                    "createdAt" to (adminSnap?.getTimestamp("createdAt") ?: existing.createdAt ?: FieldValue.serverTimestamp()),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }
                        return Result.success(existing.copy(role = effectiveAdminRole.name, permissions = perms))
                    }
                    return Result.success(existing)
                }
            }

            val assignedRole = effectiveAdminRole?.name ?: UserRole.RESIDENT.name
            val perms = permissionsForRole(effectiveAdminRole ?: UserRole.RESIDENT)
            val payload = mapOf(
                "userId" to uid,
                "email" to email,
                "displayName" to displayName,
                "role" to assignedRole,
                "language" to "bn",
                "assignedFloorId" to if (effectiveAdminRole != null) "" else "floor_1",
                "assignedApartmentId" to if (effectiveAdminRole != null) "" else "Unit 1A",
                "phone" to "",
                "permissions" to perms,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            if (effectiveAdminRole != null) {
                adminRef.set(
                    mapOf(
                        "userId" to uid,
                        "email" to email,
                        "role" to assignedRole,
                        "permissions" to perms,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            val fresh = docRef.get().await().toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: UserProfile(id = uid, userId = uid, email = email, displayName = displayName, role = assignedRole, permissions = perms)
            Result.success(fresh)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    private fun permissionsForRole(role: UserRole): List<String> = when (role) {
        UserRole.SUPER_ADMIN -> listOf("ALL")
        UserRole.MANAGER -> listOf("BILLING", "METERS", "OPERATIONS", "COMPLAINTS", "STAFF")
        UserRole.RESIDENT -> listOf("RESIDENT_SELF")
    }

    private suspend fun activeAdminUids(fallbackUid: String): List<String> {
        val fromUsers = runCatching {
            db.collection("users").get().await().documents.mapNotNull { doc ->
                val r = doc.getString("role")
                val id = doc.getString("userId") ?: doc.id
                if (r == UserRole.SUPER_ADMIN.name || r == UserRole.MANAGER.name) id else null
            }
        }.getOrDefault(emptyList())
        return (fromUsers + fallbackUid).filter { it.isNotBlank() }.distinct().take(20)
    }

    private suspend fun mergeAuthorizedUids(
        existingSnap: DocumentSnapshot,
        provided: List<String>,
        uid: String
    ): List<String> {
        val existing = (existingSnap.get("authorizedUids") as? List<*>)
            ?.filterIsInstance<String>()
            .orEmpty()
        val admins = activeAdminUids(uid)
        return (existing + provided + admins + uid)
            .filter { it.isNotBlank() }
            .distinct()
            .take(20)
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        val docRef = db.collection("users").document(uid)
        emitAll(
            docRef.snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    suspend fun updateOwnProfile(uid: String, displayName: String, phone: String, language: String): Result<Unit> {
        val path = "users/$uid"
        return try {
            val current = requireUserId()
            check(current == uid) { "Cannot update another user's profile" }
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to displayName.trim().take(120),
                    "phone" to phone.trim().take(40),
                    "language" to language,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeAllUsers(uid: String): Flow<List<UserProfile>> =
        observeListFlow("users", uid) {
            db.collection("users").snapshots().map {
                it.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        }

    suspend fun assignUserRole(
        targetUser: UserProfile,
        newRole: UserRole,
        assignedFloorId: String,
        assignedApartmentId: String
    ): Result<Unit> {
        val path = "users/${targetUser.userId}"
        return try {
            val adminUid = requireUserId()
            val perms = when (newRole) {
                UserRole.SUPER_ADMIN -> listOf("ALL")
                UserRole.MANAGER -> listOf("BILLING", "METERS", "OPERATIONS", "COMPLAINTS", "STAFF")
                UserRole.RESIDENT -> listOf("RESIDENT_SELF")
            }
            db.collection("users").document(targetUser.userId).update(
                mapOf(
                    "role" to newRole.name,
                    "assignedFloorId" to assignedFloorId,
                    "assignedApartmentId" to assignedApartmentId,
                    "permissions" to perms,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val adminRef = db.collection("admins").document(targetUser.userId)
            if (newRole == UserRole.SUPER_ADMIN || newRole == UserRole.MANAGER) {
                adminRef.set(
                    mapOf(
                        "userId" to targetUser.userId,
                        "email" to targetUser.email,
                        "role" to newRole.name,
                        "permissions" to perms,
                        "createdAt" to (targetUser.createdAt ?: FieldValue.serverTimestamp()),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                runCatching { syncAdminUidsAcrossRecords() }
            } else {
                adminRef.delete().await()
            }
            logAudit(adminUid, "ASSIGN_ROLE", "users", targetUser.userId, "Assigned ${newRole.name} to ${targetUser.email}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeAdminInvites(uid: String): Flow<List<AdminInvite>> =
        observeListFlow("admin_invites", uid) {
            db.collection("admin_invites").snapshots().map { snap ->
                snap.toObjects(AdminInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.email.lowercase() }
            }
        }

    suspend fun inviteAdminByEmail(email: String, role: UserRole): Result<Unit> {
        val cleanEmail = email.trim().lowercase()
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            return Result.failure(IllegalArgumentException("Please enter a valid Gmail address."))
        }
        if (role != UserRole.SUPER_ADMIN && role != UserRole.MANAGER) {
            return Result.failure(IllegalArgumentException("Invited role must be SUPER_ADMIN or MANAGER."))
        }
        val inviteId = emailToInviteId(cleanEmail)
        val docRef = db.collection("admin_invites").document(inviteId)
        return try {
            val uid = requireUserId()
            val existingSnap = docRef.get().await()
            val authUids = activeAdminUids(uid)
            val payload = mapOf(
                "email" to cleanEmail,
                "role" to role.name,
                "userId" to uid,
                "authorizedUids" to authUids,
                "createdAt" to (existingSnap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

            // If this Gmail user has already signed in previously, promote them immediately
            val existingUsersSnap = runCatching { db.collection("users").get().await() }.getOrNull()
            val matchedUser = existingUsersSnap
                ?.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.firstOrNull { it.email.equals(cleanEmail, ignoreCase = true) }
            if (matchedUser != null) {
                assignUserRole(matchedUser, role, matchedUser.assignedFloorId, matchedUser.assignedApartmentId)
            }

            logAudit(uid, "INVITE_ADMIN", "admin_invites", inviteId, "Authorized $cleanEmail as ${role.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteAdminInvite(inviteId: String): Result<Unit> {
        val docRef = db.collection("admin_invites").document(inviteId)
        return try {
            val uid = requireUserId()
            docRef.delete().await()
            logAudit(uid, "DELETE_ADMIN_INVITE", "admin_invites", inviteId, "Removed admin invite $inviteId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun syncAdminUidsAcrossRecords(): Result<Unit> {
        return try {
            val uid = requireUserId()
            val adminUids = activeAdminUids(uid)
            val collections = listOf(
                "floors",
                "residents",
                "monthly_bills",
                "operations_records",
                "staff",
                "salary_records",
                "complaints",
                "announcements",
                "admin_invites"
            )
            collections.forEach { col ->
                val docs = runCatching { db.collection(col).get().await().documents }.getOrDefault(emptyList())
                docs.forEach { doc ->
                    val current = (doc.get("authorizedUids") as? List<*>)
                        ?.filterIsInstance<String>()
                        .orEmpty()
                    val merged = (current + adminUids).filter { it.isNotBlank() }.distinct().take(20)
                    if (merged != current) {
                        runCatching {
                            doc.reference.update(
                                mapOf(
                                    "authorizedUids" to merged,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }
                    }
                }
            }
            logAudit(uid, "SYNC_ADMIN_ACCESS", "system", "authorizedUids", "Synced access for ${adminUids.size} admin/manager accounts")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- ROLE-SCOPED OBSERVATION FLOWS ---

    fun observeFloors(uid: String, isAdminOrManager: Boolean): Flow<List<BuildingFloor>> =
        observeListFlow("floors", uid) {
            val query = if (isAdminOrManager) {
                db.collection("floors")
            } else {
                db.collection("floors").whereEqualTo("residentUid", uid)
            }
            query.snapshots().map { snap ->
                snap.toObjects(BuildingFloor::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.floorNumber }
            }
        }

    fun observeResidents(uid: String, isAdminOrManager: Boolean): Flow<List<ResidentRecord>> =
        observeListFlow("residents", uid) {
            val query = if (isAdminOrManager) {
                db.collection("residents")
            } else {
                db.collection("residents").whereEqualTo("residentUid", uid)
            }
            query.snapshots().map { snap ->
                snap.toObjects(ResidentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.floorId }
            }
        }

    fun observeMonthlyBills(uid: String, isAdminOrManager: Boolean): Flow<List<MonthlyBill>> =
        observeListFlow("monthly_bills", uid) {
            val query = if (isAdminOrManager) {
                db.collection("monthly_bills")
            } else {
                db.collection("monthly_bills").whereEqualTo("residentUid", uid)
            }
            query.snapshots().map { snap ->
                snap.toObjects(MonthlyBill::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.monthKey }
            }
        }

    fun observeOperations(uid: String): Flow<List<OperationRecord>> =
        observeListFlow("operations_records", uid) {
            db.collection("operations_records").snapshots().map { snap ->
                snap.toObjects(OperationRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.recordDate }
            }
        }

    fun observeStaff(uid: String): Flow<List<StaffMember>> =
        observeListFlow("staff", uid) {
            db.collection("staff").snapshots().map { snap ->
                snap.toObjects(StaffMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.fullName }
            }
        }

    fun observeSalaries(uid: String): Flow<List<SalaryRecord>> =
        observeListFlow("salary_records", uid) {
            db.collection("salary_records").snapshots().map { snap ->
                snap.toObjects(SalaryRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.monthKey }
            }
        }

    fun observeComplaints(uid: String, isAdminOrManager: Boolean): Flow<List<ComplaintRecord>> =
        observeListFlow("complaints", uid) {
            val query = if (isAdminOrManager) {
                db.collection("complaints")
            } else {
                db.collection("complaints").whereEqualTo("residentUid", uid)
            }
            query.snapshots().map { snap ->
                snap.toObjects(ComplaintRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.submissionDate }
            }
        }

    fun observeAnnouncements(uid: String, isAdminOrManager: Boolean): Flow<List<AnnouncementItem>> =
        observeListFlow("announcements", uid) {
            val query = if (isAdminOrManager) {
                db.collection("announcements")
            } else {
                db.collection("announcements").whereIn("audience", listOf(NoticeAudience.PUBLIC.name, NoticeAudience.RESIDENTS.name))
            }
            query.snapshots().map { snap ->
                snap.toObjects(AnnouncementItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.eventDate }
            }
        }

    fun observeBuildingSettings(uid: String): Flow<BuildingSettings> = flow {
        val docRef = db.collection("building_settings").document("public_info")
        emitAll(
            docRef.snapshots().map { snap ->
                if (snap.exists()) {
                    val loaded = snap.toObject(BuildingSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: SampleBuildingDefaults.defaultSettings()
                    if (loaded.address == SampleBuildingDefaults.LEGACY_PLACEHOLDER_ADDRESS || loaded.address.isBlank()) {
                        loaded.copy(address = SampleBuildingDefaults.DEFAULT_ADDRESS)
                    } else {
                        loaded
                    }
                } else {
                    SampleBuildingDefaults.defaultSettings()
                }
            }.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val ex = firestoreError ?: (error as? Exception)
                if (ex != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(ex, OperationType.GET, docRef.path)
                }
                throw error
            }
        )
    }

    fun observeAuditLogs(uid: String): Flow<List<AuditLogEntry>> =
        observeListFlow("audit_logs", uid) {
            db.collection("audit_logs").snapshots().map { snap ->
                snap.toObjects(AuditLogEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
        }

    // --- WRITE OPERATIONS (Result<Unit>) ---

    suspend fun saveFloor(floor: BuildingFloor): Result<Unit> {
        val docId = floor.id.ifBlank { "floor_${floor.floorNumber}" }
        val docRef = db.collection("floors").document(docId)
        return try {
            val uid = requireUserId()
            val existingSnap = docRef.get().await()
            val mergedUids = mergeAuthorizedUids(existingSnap, floor.authorizedUids, uid)
            val payload = mapOf(
                "floorNumber" to floor.floorNumber,
                "floorLabelEn" to floor.floorLabelEn.trim().take(80),
                "floorLabelBn" to floor.floorLabelBn.trim().take(80),
                "apartmentName" to floor.apartmentName.trim().take(100),
                "occupancyType" to floor.occupancyType,
                "ownerName" to floor.ownerName.trim().take(120),
                "ownerPhone" to floor.ownerPhone.trim().take(40),
                "tenantName" to floor.tenantName.trim().take(120),
                "tenantPhone" to floor.tenantPhone.trim().take(40),
                "familyMembers" to floor.familyMembers.coerceIn(0L, 50L),
                "monthlyRent" to floor.monthlyRent.coerceAtLeast(0.0),
                "serviceCharge" to floor.serviceCharge.coerceAtLeast(0.0),
                "notes" to floor.notes.trim().take(1000),
                "residentUid" to floor.residentUid.trim().take(128),
                "gasMeterNo" to floor.gasMeterNo.trim().take(64),
                "elecMeterNo" to floor.elecMeterNo.trim().take(64),
                "photoUris" to floor.photoUris.take(10),
                "documentNames" to floor.documentNames.take(10),
                "sampleData" to floor.sampleData,
                "userId" to uid,
                "authorizedUids" to mergedUids,
                "createdAt" to (existingSnap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            logAudit(uid, if (existingSnap.exists()) "UPDATE_FLOOR" else "CREATE_FLOOR", "floors", docId, "Saved floor ${floor.floorLabelEn}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveResident(resident: ResidentRecord): Result<Unit> {
        val docRef = if (resident.id.isBlank()) {
            db.collection("residents").document()
        } else {
            db.collection("residents").document(resident.id)
        }
        return try {
            val uid = requireUserId()
            val existingSnap = docRef.get().await()
            val mergedUids = mergeAuthorizedUids(existingSnap, resident.authorizedUids, uid)
            val payload = mapOf(
                "fullName" to resident.fullName.trim().take(120),
                "mobile" to resident.mobile.trim().take(40),
                "altMobile" to resident.altMobile.trim().take(40),
                "floorId" to resident.floorId.trim().take(64),
                "apartmentNo" to resident.apartmentNo.trim().take(64),
                "familyMembers" to resident.familyMembers.coerceIn(0L, 50L),
                "occupancyType" to resident.occupancyType,
                "status" to resident.status,
                "permanentAddress" to resident.permanentAddress.trim().take(300),
                "moveInDate" to resident.moveInDate.trim().take(40),
                "moveOutDate" to resident.moveOutDate.trim().take(40),
                "monthlyRent" to resident.monthlyRent.coerceAtLeast(0.0),
                "serviceCharge" to resident.serviceCharge.coerceAtLeast(0.0),
                "emergencyContact" to resident.emergencyContact.trim().take(120),
                "notes" to resident.notes.trim().take(1000),
                "photoUri" to resident.photoUri.trim().take(500),
                "residentUid" to resident.residentUid.trim().take(128),
                "sampleData" to resident.sampleData,
                "userId" to uid,
                "authorizedUids" to mergedUids,
                "createdAt" to (existingSnap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            logAudit(uid, if (existingSnap.exists()) "UPDATE_RESIDENT" else "CREATE_RESIDENT", "residents", docRef.id, "Saved resident ${resident.fullName}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteResident(residentId: String): Result<Unit> {
        val docRef = db.collection("residents").document(residentId)
        return try {
            val uid = requireUserId()
            docRef.delete().await()
            logAudit(uid, "DELETE_RESIDENT", "residents", residentId, "Deleted resident $residentId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveMonthlyBill(bill: MonthlyBill): Result<Unit> {
        // Historical preservation: unique key per month + floor unless editing existing bill ID
        val docId = bill.id.ifBlank { "bill_${bill.monthKey.replace("-", "_")}_${bill.floorId}" }
        val docRef = db.collection("monthly_bills").document(docId)
        return try {
            val uid = requireUserId()
            val existingSnap = docRef.get().await()
            val gasCons = (bill.gasCurrReading - bill.gasPrevReading).coerceAtLeast(0.0)
            val elecCons = (bill.elecCurrReading - bill.elecPrevReading).coerceAtLeast(0.0)
            val total = (
                bill.rentAmount + bill.serviceCharge + bill.additionalCharges +
                    bill.gasBill + bill.elecBill + bill.garbageFee +
                    bill.waterBill + bill.cleaningFee + bill.maintenanceFee + bill.otherCharges
                ).coerceAtLeast(0.0)
            val paid = bill.paidAmount.coerceIn(0.0, total)
            val outstanding = (total - paid).coerceAtLeast(0.0)
            val computedStatus = when {
                total > 0 && paid >= total -> PaymentStatus.PAID.name
                paid > 0 -> PaymentStatus.PARTIAL.name
                else -> PaymentStatus.UNPAID.name
            }
            val payload = mapOf(
                "monthKey" to bill.monthKey.trim().take(20),
                "floorId" to bill.floorId.trim().take(64),
                "apartmentNo" to bill.apartmentNo.trim().take(64),
                "residentUid" to bill.residentUid.trim().take(128),
                "rentAmount" to bill.rentAmount.coerceAtLeast(0.0),
                "serviceCharge" to bill.serviceCharge.coerceAtLeast(0.0),
                "additionalCharges" to bill.additionalCharges.coerceAtLeast(0.0),
                "gasMeterNo" to bill.gasMeterNo.trim().take(64),
                "gasPrevReading" to bill.gasPrevReading.coerceAtLeast(0.0),
                "gasCurrReading" to bill.gasCurrReading.coerceAtLeast(0.0),
                "gasConsumption" to gasCons,
                "gasLoadingQty" to bill.gasLoadingQty.coerceAtLeast(0.0),
                "gasLoadingAmount" to bill.gasLoadingAmount.coerceAtLeast(0.0),
                "gasBill" to bill.gasBill.coerceAtLeast(0.0),
                "elecMeterNo" to bill.elecMeterNo.trim().take(64),
                "elecPrevReading" to bill.elecPrevReading.coerceAtLeast(0.0),
                "elecCurrReading" to bill.elecCurrReading.coerceAtLeast(0.0),
                "elecConsumption" to elecCons,
                "elecBill" to bill.elecBill.coerceAtLeast(0.0),
                "garbageFee" to bill.garbageFee.coerceAtLeast(0.0),
                "waterBill" to bill.waterBill.coerceAtLeast(0.0),
                "cleaningFee" to bill.cleaningFee.coerceAtLeast(0.0),
                "maintenanceFee" to bill.maintenanceFee.coerceAtLeast(0.0),
                "otherCharges" to bill.otherCharges.coerceAtLeast(0.0),
                "totalBill" to total,
                "paidAmount" to paid,
                "outstandingAmount" to outstanding,
                "paymentStatus" to computedStatus,
                "paymentMethod" to bill.paymentMethod.trim().take(60),
                "paymentDate" to bill.paymentDate.trim().take(40),
                "notes" to bill.notes.trim().take(1000),
                "sampleData" to bill.sampleData,
                "userId" to uid,
                "authorizedUids" to mergeAuthorizedUids(existingSnap, bill.authorizedUids, uid),
                "createdAt" to (existingSnap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            logAudit(uid, if (existingSnap.exists()) "UPDATE_BILL" else "CREATE_BILL", "monthly_bills", docId, "Saved ${bill.monthKey} bill for ${bill.apartmentNo} (Total: ৳${total.toLong()})")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteMonthlyBill(billId: String): Result<Unit> {
        val docRef = db.collection("monthly_bills").document(billId)
        return try {
            val uid = requireUserId()
            docRef.delete().await()
            logAudit(uid, "DELETE_BILL", "monthly_bills", billId, "Deleted bill $billId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveOperationRecord(record: OperationRecord): Result<Unit> {
        val docRef = if (record.id.isBlank()) {
            db.collection("operations_records").document()
        } else {
            db.collection("operations_records").document(record.id)
        }
        return try {
            val uid = requireUserId()
            val existingSnap = docRef.get().await()
            val payload = mapOf(
                "moduleType" to record.moduleType,
                "title" to record.title.trim().take(150),
                "description" to record.description.trim().take(1000),
                "providerOrSupplier" to record.providerOrSupplier.trim().take(150),
                "quantity" to record.quantity.coerceAtLeast(0.0),
                "unitCost" to record.unitCost.coerceAtLeast(0.0),
                "totalAmount" to record.totalAmount.coerceAtLeast(0.0),
                "meterOrHours" to record.meterOrHours.coerceAtLeast(0.0),
                "remainingBalance" to record.remainingBalance.coerceAtLeast(0.0),
                "recordDate" to record.recordDate.trim().take(40),
                "status" to record.status.trim().take(40),
                "notes" to record.notes.trim().take(1000),
                "sampleData" to record.sampleData,
                "userId" to uid,
                "authorizedUids" to mergeAuthorizedUids(existingSnap, record.authorizedUids, uid),
                "createdAt" to (existingSnap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            logAudit(uid, "SAVE_OPERATION", "operations_records", docRef.id, "${record.moduleType}: ${record.title}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteOperationRecord(recordId: String): Result<Unit> {
        val docRef = db.collection("operations_records").document(recordId)
        return try {
            val uid = requireUserId()
            docRef.delete().await()
            logAudit(uid, "DELETE_OPERATION", "operations_records", recordId, "Deleted operation $recordId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveStaffMember(staff: StaffMember): Result<Unit> {
        val docRef = if (staff.id.isBlank()) db.collection("staff").document() else db.collection("staff").document(staff.id)
        return try {
            val uid = requireUserId()
            val existingSnap = docRef.get().await()
            val payload = mapOf(
                "fullName" to staff.fullName.trim().take(120),
                "mobile" to staff.mobile.trim().take(40),
                "designation" to staff.designation.trim().take(80),
                "joiningDate" to staff.joiningDate.trim().take(40),
                "monthlySalary" to staff.monthlySalary.coerceAtLeast(0.0),
                "employmentStatus" to staff.employmentStatus,
                "permanentAddress" to staff.permanentAddress.trim().take(300),
                "emergencyContact" to staff.emergencyContact.trim().take(120),
                "notes" to staff.notes.trim().take(1000),
                "photoUri" to staff.photoUri.trim().take(500),
                "sampleData" to staff.sampleData,
                "userId" to uid,
                "authorizedUids" to mergeAuthorizedUids(existingSnap, staff.authorizedUids, uid),
                "createdAt" to (existingSnap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            logAudit(uid, "SAVE_STAFF", "staff", docRef.id, "Saved staff ${staff.fullName}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteStaffMember(staffId: String): Result<Unit> {
        val docRef = db.collection("staff").document(staffId)
        return try {
            val uid = requireUserId()
            docRef.delete().await()
            logAudit(uid, "DELETE_STAFF", "staff", staffId, "Deleted staff $staffId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveSalaryRecord(salary: SalaryRecord): Result<Unit> {
        val docRef = if (salary.id.isBlank()) {
            db.collection("salary_records").document("sal_${salary.monthKey.replace("-", "_")}_${salary.staffId}")
        } else {
            db.collection("salary_records").document(salary.id)
        }
        return try {
            val uid = requireUserId()
            val existingSnap = docRef.get().await()
            val net = (salary.baseSalary + salary.bonusAmount - salary.advanceAmount).coerceAtLeast(0.0)
            val payload = mapOf(
                "staffId" to salary.staffId,
                "staffName" to salary.staffName.trim().take(120),
                "monthKey" to salary.monthKey.trim().take(20),
                "presentDays" to salary.presentDays.coerceIn(0L, 31L),
                "absentDays" to salary.absentDays.coerceIn(0L, 31L),
                "baseSalary" to salary.baseSalary.coerceAtLeast(0.0),
                "advanceAmount" to salary.advanceAmount.coerceAtLeast(0.0),
                "bonusAmount" to salary.bonusAmount.coerceAtLeast(0.0),
                "netSalary" to net,
                "paymentStatus" to salary.paymentStatus,
                "paymentDate" to salary.paymentDate.trim().take(40),
                "notes" to salary.notes.trim().take(1000),
                "sampleData" to salary.sampleData,
                "userId" to uid,
                "authorizedUids" to mergeAuthorizedUids(existingSnap, salary.authorizedUids, uid),
                "createdAt" to (existingSnap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            logAudit(uid, "SAVE_SALARY", "salary_records", docRef.id, "Saved salary ${salary.monthKey} for ${salary.staffName}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun submitComplaintOrSuggestion(complaint: ComplaintRecord): Result<Unit> {
        val docRef = db.collection("complaints").document()
        return try {
            val uid = requireUserId()
            val payload = mapOf(
                "recordType" to complaint.recordType,
                "residentUid" to uid,
                "residentName" to complaint.residentName.trim().take(120),
                "floorId" to complaint.floorId.trim().take(64),
                "apartmentNo" to complaint.apartmentNo.trim().take(64),
                "mobile" to complaint.mobile.trim().take(40),
                "title" to complaint.title.trim().take(150),
                "category" to complaint.category.trim().take(60),
                "description" to complaint.description.trim().take(2000),
                "attachmentUris" to complaint.attachmentUris.take(5),
                "status" to ComplaintStatus.SUBMITTED.name,
                "submissionDate" to complaint.submissionDate.trim().take(40),
                "publishedAsNotice" to false,
                "sampleData" to false,
                "userId" to uid,
                "authorizedUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateComplaintAdmin(
        complaintId: String,
        newStatus: ComplaintStatus,
        assignedStaff: String,
        adminResponse: String,
        resolutionDate: String,
        publishAsNotice: Boolean
    ): Result<Unit> {
        val docRef = db.collection("complaints").document(complaintId)
        return try {
            val uid = requireUserId()
            docRef.update(
                mapOf(
                    "status" to newStatus.name,
                    "assignedStaff" to assignedStaff.trim().take(120),
                    "adminResponse" to adminResponse.trim().take(2000),
                    "resolutionDate" to resolutionDate.trim().take(40),
                    "publishedAsNotice" to publishAsNotice,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAudit(uid, "UPDATE_COMPLAINT", "complaints", complaintId, "Status -> ${newStatus.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteComplaint(complaintId: String): Result<Unit> {
        val docRef = db.collection("complaints").document(complaintId)
        return try {
            val uid = requireUserId()
            docRef.delete().await()
            logAudit(uid, "DELETE_COMPLAINT", "complaints", complaintId, "Deleted complaint $complaintId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveAnnouncement(item: AnnouncementItem): Result<Unit> {
        val docRef = if (item.id.isBlank()) db.collection("announcements").document() else db.collection("announcements").document(item.id)
        return try {
            val uid = requireUserId()
            val existingSnap = docRef.get().await()
            val payload = mapOf(
                "title" to item.title.trim().take(160),
                "titleBn" to item.titleBn.trim().ifBlank { item.title }.take(160),
                "body" to item.body.trim().take(3000),
                "bodyBn" to item.bodyBn.trim().ifBlank { item.body }.take(3000),
                "category" to item.category.trim().take(60),
                "audience" to item.audience,
                "eventDate" to item.eventDate.trim().take(40),
                "calendarEvent" to item.calendarEvent,
                "sampleData" to item.sampleData,
                "userId" to uid,
                "authorizedUids" to mergeAuthorizedUids(existingSnap, item.authorizedUids, uid),
                "createdAt" to (existingSnap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            logAudit(uid, "SAVE_ANNOUNCEMENT", "announcements", docRef.id, "Published ${item.audience} notice: ${item.title}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteAnnouncement(announcementId: String): Result<Unit> {
        val docRef = db.collection("announcements").document(announcementId)
        return try {
            val uid = requireUserId()
            docRef.delete().await()
            logAudit(uid, "DELETE_ANNOUNCEMENT", "announcements", announcementId, "Deleted announcement $announcementId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveBuildingSettings(settings: BuildingSettings): Result<Unit> {
        val docRef = db.collection("building_settings").document("public_info")
        return try {
            val uid = requireUserId()
            val existingSnap = docRef.get().await()
            val payload = mapOf(
                "buildingNameBn" to settings.buildingNameBn.trim().take(120),
                "buildingNameEn" to settings.buildingNameEn.trim().take(120),
                "descriptionBn" to settings.descriptionBn.trim().take(2000),
                "descriptionEn" to settings.descriptionEn.trim().take(2000),
                "address" to settings.address.trim().take(300),
                "googleMapsUrl" to settings.googleMapsUrl.trim().take(500),
                "publicPhone" to settings.publicPhone.trim().take(40),
                "emergencyPhone" to settings.emergencyPhone.trim().take(40),
                "facilities" to settings.facilities.take(20),
                "showPhotosPublic" to settings.showPhotosPublic,
                "showFacilitiesPublic" to settings.showFacilitiesPublic,
                "showNoticesPublic" to settings.showNoticesPublic,
                "showMapPublic" to settings.showMapPublic,
                "showQrPublic" to settings.showQrPublic,
                "currencySymbol" to settings.currencySymbol.trim().ifBlank { "৳" }.take(8),
                "defaultLanguage" to settings.defaultLanguage,
                "userId" to uid,
                "createdAt" to (existingSnap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            logAudit(uid, "UPDATE_SETTINGS", "building_settings", "public_info", "Updated building & public visibility settings")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    private suspend fun logAudit(
        actorUid: String,
        action: String,
        entityType: String,
        entityId: String,
        summary: String
    ) {
        try {
            db.collection("audit_logs").document().set(
                mapOf(
                    "actorUid" to actorUid,
                    "actorEmail" to currentEmail().ifBlank { actorUid },
                    "action" to action.take(80),
                    "entityType" to entityType.take(80),
                    "entityId" to entityId.take(128),
                    "summary" to summary.take(500),
                    "userId" to actorUid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
            // Best-effort audit log; primary write already logged if failed
        }
    }

    // --- SEED SAMPLE G+7 DATA (Clearly Marked sampleData = true) ---
    suspend fun seedInitialSampleData(): Result<Unit> {
        return try {
            val uid = requireUserId()
            // 1. Seed 9 G+7 Floors (Ground, 1st..7th, Rooftop)
            SampleBuildingDefaults.defaultSampleFloors().forEach { floor ->
                saveFloor(floor.copy(authorizedUids = listOf(uid), sampleData = true))
            }
            // 2. Seed Sample Residents
            val sampleResidents = listOf(
                ResidentRecord(
                    id = "res_sample_1a",
                    fullName = "Md. Tariqul Islam (Sample)",
                    mobile = "+880 1711-000101",
                    floorId = "floor_1",
                    apartmentNo = "Unit 1A",
                    familyMembers = 4L,
                    occupancyType = ResidentType.TENANT.name,
                    status = ResidentStatus.ACTIVE.name,
                    permanentAddress = "Rajshahi, Bangladesh",
                    moveInDate = "2025-01-01",
                    monthlyRent = 28000.0,
                    serviceCharge = 3500.0,
                    emergencyContact = "+880 1811-000101",
                    notes = "SAMPLE DATA: 1st Floor Rental Tenant",
                    sampleData = true,
                    authorizedUids = listOf(uid)
                ),
                ResidentRecord(
                    id = "res_sample_2a",
                    fullName = "Farhana Yasmin (Sample)",
                    mobile = "+880 1711-000202",
                    floorId = "floor_2",
                    apartmentNo = "Unit 2A",
                    familyMembers = 3L,
                    occupancyType = ResidentType.TENANT.name,
                    status = ResidentStatus.ACTIVE.name,
                    permanentAddress = "Sylhet, Bangladesh",
                    moveInDate = "2025-03-15",
                    monthlyRent = 29000.0,
                    serviceCharge = 3500.0,
                    emergencyContact = "+880 1811-000202",
                    notes = "SAMPLE DATA: 2nd Floor Rental Tenant",
                    sampleData = true,
                    authorizedUids = listOf(uid)
                ),
                ResidentRecord(
                    id = "res_sample_3a",
                    fullName = "Engr. Kamrul Hasan (Sample)",
                    mobile = "+880 1711-000303",
                    floorId = "floor_3",
                    apartmentNo = "Unit 3A",
                    familyMembers = 4L,
                    occupancyType = ResidentType.OWNER.name,
                    status = ResidentStatus.ACTIVE.name,
                    permanentAddress = "Dhaka, Bangladesh",
                    moveInDate = "2023-06-01",
                    monthlyRent = 0.0,
                    serviceCharge = 3500.0,
                    emergencyContact = "+880 1811-000303",
                    notes = "SAMPLE DATA: 3rd Floor Owner",
                    sampleData = true,
                    authorizedUids = listOf(uid)
                )
            )
            sampleResidents.forEach { saveResident(it) }

            // 3. Seed Sample Monthly Bills (2026-11 and 2026-12 historical preservation)
            val bills = listOf(
                MonthlyBill(
                    id = "bill_2026_12_floor_1",
                    monthKey = "2026-12",
                    floorId = "floor_1",
                    apartmentNo = "Unit 1A",
                    rentAmount = 28000.0,
                    serviceCharge = 3500.0,
                    gasMeterNo = "TITAS-101",
                    gasPrevReading = 410.0,
                    gasCurrReading = 455.0,
                    gasLoadingQty = 1.0,
                    gasLoadingAmount = 1080.0,
                    gasBill = 1080.0,
                    elecMeterNo = "DESCO-101",
                    elecPrevReading = 3120.0,
                    elecCurrReading = 3380.0,
                    elecBill = 2340.0,
                    garbageFee = 300.0,
                    waterBill = 750.0,
                    cleaningFee = 400.0,
                    maintenanceFee = 500.0,
                    paidAmount = 36870.0,
                    paymentMethod = "Bank Transfer",
                    paymentDate = "2026-12-02",
                    notes = "SAMPLE DATA",
                    sampleData = true,
                    authorizedUids = listOf(uid)
                ),
                MonthlyBill(
                    id = "bill_2026_12_floor_2",
                    monthKey = "2026-12",
                    floorId = "floor_2",
                    apartmentNo = "Unit 2A",
                    rentAmount = 29000.0,
                    serviceCharge = 3500.0,
                    gasMeterNo = "TITAS-202",
                    gasPrevReading = 350.0,
                    gasCurrReading = 390.0,
                    gasLoadingQty = 1.0,
                    gasLoadingAmount = 1080.0,
                    gasBill = 1080.0,
                    elecMeterNo = "DESCO-202",
                    elecPrevReading = 2800.0,
                    elecCurrReading = 3040.0,
                    elecBill = 2160.0,
                    garbageFee = 300.0,
                    waterBill = 750.0,
                    cleaningFee = 400.0,
                    maintenanceFee = 500.0,
                    paidAmount = 20000.0,
                    paymentMethod = "bKash",
                    paymentDate = "2026-12-03",
                    notes = "SAMPLE DATA: Partial payment",
                    sampleData = true,
                    authorizedUids = listOf(uid)
                ),
                MonthlyBill(
                    id = "bill_2026_12_floor_3",
                    monthKey = "2026-12",
                    floorId = "floor_3",
                    apartmentNo = "Unit 3A",
                    rentAmount = 0.0,
                    serviceCharge = 3500.0,
                    gasMeterNo = "TITAS-303",
                    gasPrevReading = 520.0,
                    gasCurrReading = 562.0,
                    gasBill = 1080.0,
                    elecMeterNo = "DESCO-303",
                    elecPrevReading = 4100.0,
                    elecCurrReading = 4390.0,
                    elecBill = 2610.0,
                    garbageFee = 300.0,
                    waterBill = 750.0,
                    cleaningFee = 400.0,
                    maintenanceFee = 500.0,
                    paidAmount = 0.0,
                    notes = "SAMPLE DATA: Owner service & utility bill",
                    sampleData = true,
                    authorizedUids = listOf(uid)
                )
            )
            bills.forEach { saveMonthlyBill(it) }

            // 4. Seed Building Operations
            val ops = listOf(
                OperationRecord(
                    id = "op_sample_gen",
                    moduleType = OperationModuleType.GENERATOR.name,
                    title = "100 kVA Diesel Refill (Sample)",
                    description = "Standby generator diesel refuel & 12h test run",
                    providerOrSupplier = "Padma Fuel Station",
                    quantity = 60.0,
                    unitCost = 109.0,
                    totalAmount = 6540.0,
                    meterOrHours = 342.5,
                    remainingBalance = 85.0,
                    recordDate = "2026-12-01",
                    status = "Completed",
                    sampleData = true,
                    authorizedUids = listOf(uid)
                ),
                OperationRecord(
                    id = "op_sample_lift",
                    moduleType = OperationModuleType.LIFT.name,
                    title = "Passenger Lift Monthly Servicing (Sample)",
                    description = "8-passenger lift cable lubrication & sensor check",
                    providerOrSupplier = "Sigma Elevator BD",
                    quantity = 1.0,
                    unitCost = 4500.0,
                    totalAmount = 4500.0,
                    recordDate = "2026-12-02",
                    status = "Inspected",
                    sampleData = true,
                    authorizedUids = listOf(uid)
                ),
                OperationRecord(
                    id = "op_sample_water",
                    moduleType = OperationModuleType.WATER.name,
                    title = "Submersible Water Pump Check (Sample)",
                    description = "Main tank valve & pressure gauge maintenance",
                    providerOrSupplier = "Dhaka Pump Care",
                    quantity = 1.0,
                    unitCost = 1800.0,
                    totalAmount = 1800.0,
                    recordDate = "2026-11-28",
                    status = "Completed",
                    sampleData = true,
                    authorizedUids = listOf(uid)
                )
            )
            ops.forEach { saveOperationRecord(it) }

            // 5. Seed Staff & Salaries
            val staff1 = StaffMember(
                id = "staff_sample_1",
                fullName = "Md. Rahim Mia (Sample)",
                mobile = "+880 1755-111222",
                designation = "Chief Security Guard",
                joiningDate = "2023-02-01",
                monthlySalary = 14000.0,
                employmentStatus = EmploymentStatus.ACTIVE.name,
                permanentAddress = "Mymensingh, Bangladesh",
                sampleData = true,
                authorizedUids = listOf(uid)
            )
            val staff2 = StaffMember(
                id = "staff_sample_2",
                fullName = "Abdul Karim (Sample)",
                mobile = "+880 1755-333444",
                designation = "Caretaker & Lift Operator",
                joiningDate = "2024-01-10",
                monthlySalary = 16000.0,
                employmentStatus = EmploymentStatus.ACTIVE.name,
                permanentAddress = "Comilla, Bangladesh",
                sampleData = true,
                authorizedUids = listOf(uid)
            )
            saveStaffMember(staff1)
            saveStaffMember(staff2)

            saveSalaryRecord(
                SalaryRecord(
                    id = "sal_2026_12_staff_1",
                    staffId = "staff_sample_1",
                    staffName = staff1.fullName,
                    monthKey = "2026-12",
                    presentDays = 28L,
                    absentDays = 2L,
                    baseSalary = 14000.0,
                    advanceAmount = 2000.0,
                    bonusAmount = 1000.0,
                    paymentStatus = PaymentStatus.PAID.name,
                    paymentDate = "2026-12-03",
                    sampleData = true,
                    authorizedUids = listOf(uid)
                )
            )

            // 6. Seed Public & Resident Announcements + Calendar Events
            SampleBuildingDefaults.defaultPublicNotices().forEach { notice ->
                saveAnnouncement(notice.copy(authorizedUids = listOf(uid)))
            }
            saveAnnouncement(
                AnnouncementItem(
                    id = "sample_cal_meeting",
                    title = "Monthly Flat Owners & Welfare Meeting",
                    titleBn = "মাসিক ফ্ল্যাট মালিক ও কল্যাণ সভা",
                    body = "Monthly financial review and rooftop garden maintenance discussion at 7:30 PM.",
                    bodyBn = "সন্ধ্যা ৭:৩০ টায় মাসিক আয়-ব্যয় পর্যালোচনা ও ছাদ বাগান নিয়ে সভা।",
                    category = "Meeting",
                    audience = NoticeAudience.RESIDENTS.name,
                    eventDate = "2026-12-10",
                    calendarEvent = true,
                    sampleData = true,
                    authorizedUids = listOf(uid)
                )
            )

            // 7. Save default building settings
            saveBuildingSettings(SampleBuildingDefaults.defaultSettings())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun buildBackupJson(
        floors: List<BuildingFloor>,
        residents: List<ResidentRecord>,
        bills: List<MonthlyBill>,
        operations: List<OperationRecord>,
        staff: List<StaffMember>,
        salaries: List<SalaryRecord>,
        complaints: List<ComplaintRecord>,
        announcements: List<AnnouncementItem>
    ): String {
        val root = JSONObject()
        root.put("building", "Satti Tarar Timir (Seven Stars Residence)")
        root.put("exportedAtBst", com.example.util.BangladeshClock.now().isoDate)
        root.put("floorsCount", floors.size)
        root.put("residentsCount", residents.size)
        root.put("billsCount", bills.size)
        root.put("operationsCount", operations.size)
        root.put("staffCount", staff.size)
        root.put("salariesCount", salaries.size)
        root.put("complaintsCount", complaints.size)
        root.put("announcementsCount", announcements.size)

        val billsArr = JSONArray()
        bills.forEach { b ->
            billsArr.put(JSONObject().apply {
                put("id", b.id)
                put("monthKey", b.monthKey)
                put("floorId", b.floorId)
                put("apartmentNo", b.apartmentNo)
                put("totalBill", b.totalBill)
                put("paidAmount", b.paidAmount)
                put("outstandingAmount", b.outstandingAmount)
                put("status", b.paymentStatus)
            })
        }
        root.put("monthly_bills", billsArr)
        return root.toString(2)
    }
}
