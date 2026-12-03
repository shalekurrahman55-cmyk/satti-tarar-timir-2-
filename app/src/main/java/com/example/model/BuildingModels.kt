package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

enum class PortalMode {
    PUBLIC, RESIDENT, ADMIN
}

enum class UserRole {
    SUPER_ADMIN, MANAGER, RESIDENT;

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: RESIDENT
    }
}

enum class OccupancyType {
    RENTAL, OWNER_OCCUPIED, MANAGEMENT;

    companion object {
        fun fromRaw(raw: String?): OccupancyType =
            entries.firstOrNull { it.name == raw } ?: OWNER_OCCUPIED
    }
}

enum class ResidentType {
    OWNER, TENANT;

    companion object {
        fun fromRaw(raw: String?): ResidentType =
            entries.firstOrNull { it.name == raw } ?: OWNER
    }
}

enum class ResidentStatus {
    ACTIVE, FORMER;

    companion object {
        fun fromRaw(raw: String?): ResidentStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class PaymentStatus {
    PAID, UNPAID, PARTIAL;

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: UNPAID
    }
}

enum class OperationModuleType(val labelBn: String, val labelEn: String) {
    GAS_LOADING("গ্যাস লোডিং", "Gas Loading"),
    LIFT("লিফট ব্যবস্থাপনা", "Lift Management"),
    GENERATOR("জেনারেটর ও জ্বালানি", "Generator & Fuel"),
    WATER("পানি ও পাম্প", "Water & Pump"),
    CLEANING("পরিচ্ছন্নতা ও বর্জ্য", "Cleaning & Waste"),
    SECURITY("নিরাপত্তা ব্যবস্থা", "Security"),
    MAINTENANCE("বৈদ্যুতিক ও সাধারণ রক্ষণাবেক্ষণ", "Electrical & General Maintenance");

    companion object {
        fun fromRaw(raw: String?): OperationModuleType =
            entries.firstOrNull { it.name == raw } ?: MAINTENANCE
    }
}

enum class EmploymentStatus {
    ACTIVE, ON_LEAVE, INACTIVE;

    companion object {
        fun fromRaw(raw: String?): EmploymentStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class ComplaintType {
    COMPLAINT, SUGGESTION;

    companion object {
        fun fromRaw(raw: String?): ComplaintType =
            entries.firstOrNull { it.name == raw } ?: COMPLAINT
    }
}

enum class ComplaintStatus {
    SUBMITTED, PENDING, IN_PROGRESS, RESOLVED, CLOSED;

    companion object {
        fun fromRaw(raw: String?): ComplaintStatus =
            entries.firstOrNull { it.name == raw } ?: SUBMITTED
    }
}

enum class NoticeAudience {
    PUBLIC, RESIDENTS, ADMIN;

    companion object {
        fun fromRaw(raw: String?): NoticeAudience =
            entries.firstOrNull { it.name == raw } ?: RESIDENTS
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = UserRole.RESIDENT.name,
    val language: String = "bn",
    val assignedFloorId: String = "",
    val assignedApartmentId: String = "",
    val phone: String = "",
    val permissions: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminRoleRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val role: String = UserRole.MANAGER.name,
    val permissions: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminInvite(
    @DocumentId val id: String = "",
    val email: String = "",
    val role: String = UserRole.SUPER_ADMIN.name,
    val userId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

fun emailToInviteId(email: String): String =
    email.trim().lowercase().replace(Regex("[^a-z0-9]"), "_")

@Keep
@IgnoreExtraProperties
data class BuildingFloor(
    @DocumentId val id: String = "",
    val floorNumber: Long = 0L,
    val floorLabelEn: String = "",
    val floorLabelBn: String = "",
    val apartmentName: String = "",
    val occupancyType: String = OccupancyType.OWNER_OCCUPIED.name,
    val ownerName: String = "",
    val ownerPhone: String = "",
    val tenantName: String = "",
    val tenantPhone: String = "",
    val familyMembers: Long = 0L,
    val monthlyRent: Double = 0.0,
    val serviceCharge: Double = 0.0,
    val notes: String = "",
    val residentUid: String = "",
    val gasMeterNo: String = "",
    val elecMeterNo: String = "",
    val photoUris: List<String> = emptyList(),
    val documentNames: List<String> = emptyList(),
    val sampleData: Boolean = false,
    val userId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ResidentRecord(
    @DocumentId val id: String = "",
    val fullName: String = "",
    val mobile: String = "",
    val altMobile: String = "",
    val floorId: String = "",
    val apartmentNo: String = "",
    val familyMembers: Long = 1L,
    val occupancyType: String = ResidentType.OWNER.name,
    val status: String = ResidentStatus.ACTIVE.name,
    val permanentAddress: String = "",
    val moveInDate: String = "",
    val moveOutDate: String = "",
    val monthlyRent: Double = 0.0,
    val serviceCharge: Double = 0.0,
    val emergencyContact: String = "",
    val notes: String = "",
    val photoUri: String = "",
    val residentUid: String = "",
    val sampleData: Boolean = false,
    val userId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MonthlyBill(
    @DocumentId val id: String = "",
    val monthKey: String = "",
    val floorId: String = "",
    val apartmentNo: String = "",
    val residentUid: String = "",
    val rentAmount: Double = 0.0,
    val serviceCharge: Double = 0.0,
    val additionalCharges: Double = 0.0,
    val gasMeterNo: String = "",
    val gasPrevReading: Double = 0.0,
    val gasCurrReading: Double = 0.0,
    val gasConsumption: Double = 0.0,
    val gasLoadingQty: Double = 0.0,
    val gasLoadingAmount: Double = 0.0,
    val gasBill: Double = 0.0,
    val elecMeterNo: String = "",
    val elecPrevReading: Double = 0.0,
    val elecCurrReading: Double = 0.0,
    val elecConsumption: Double = 0.0,
    val elecBill: Double = 0.0,
    val garbageFee: Double = 0.0,
    val waterBill: Double = 0.0,
    val cleaningFee: Double = 0.0,
    val maintenanceFee: Double = 0.0,
    val otherCharges: Double = 0.0,
    val totalBill: Double = 0.0,
    val paidAmount: Double = 0.0,
    val outstandingAmount: Double = 0.0,
    val paymentStatus: String = PaymentStatus.UNPAID.name,
    val paymentMethod: String = "",
    val paymentDate: String = "",
    val notes: String = "",
    val sampleData: Boolean = false,
    val userId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OperationRecord(
    @DocumentId val id: String = "",
    val moduleType: String = OperationModuleType.MAINTENANCE.name,
    val title: String = "",
    val description: String = "",
    val providerOrSupplier: String = "",
    val quantity: Double = 0.0,
    val unitCost: Double = 0.0,
    val totalAmount: Double = 0.0,
    val meterOrHours: Double = 0.0,
    val remainingBalance: Double = 0.0,
    val recordDate: String = "",
    val status: String = "Completed",
    val notes: String = "",
    val sampleData: Boolean = false,
    val userId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StaffMember(
    @DocumentId val id: String = "",
    val fullName: String = "",
    val mobile: String = "",
    val designation: String = "",
    val joiningDate: String = "",
    val monthlySalary: Double = 0.0,
    val employmentStatus: String = EmploymentStatus.ACTIVE.name,
    val permanentAddress: String = "",
    val emergencyContact: String = "",
    val notes: String = "",
    val photoUri: String = "",
    val sampleData: Boolean = false,
    val userId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SalaryRecord(
    @DocumentId val id: String = "",
    val staffId: String = "",
    val staffName: String = "",
    val monthKey: String = "",
    val presentDays: Long = 26L,
    val absentDays: Long = 0L,
    val baseSalary: Double = 0.0,
    val advanceAmount: Double = 0.0,
    val bonusAmount: Double = 0.0,
    val netSalary: Double = 0.0,
    val paymentStatus: String = PaymentStatus.UNPAID.name,
    val paymentDate: String = "",
    val notes: String = "",
    val sampleData: Boolean = false,
    val userId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ComplaintRecord(
    @DocumentId val id: String = "",
    val recordType: String = ComplaintType.COMPLAINT.name,
    val residentUid: String = "",
    val residentName: String = "",
    val floorId: String = "",
    val apartmentNo: String = "",
    val mobile: String = "",
    val title: String = "",
    val category: String = "Maintenance",
    val description: String = "",
    val attachmentUris: List<String> = emptyList(),
    val status: String = ComplaintStatus.SUBMITTED.name,
    val submissionDate: String = "",
    val assignedStaff: String = "",
    val adminResponse: String = "",
    val resolutionDate: String = "",
    val publishedAsNotice: Boolean = false,
    val sampleData: Boolean = false,
    val userId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AnnouncementItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val titleBn: String = "",
    val body: String = "",
    val bodyBn: String = "",
    val category: String = "General",
    val audience: String = NoticeAudience.RESIDENTS.name,
    val eventDate: String = "",
    val calendarEvent: Boolean = false,
    val sampleData: Boolean = false,
    val userId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BuildingSettings(
    @DocumentId val id: String = "public_info",
    val buildingNameBn: String = "সাতটি তারার তিমির",
    val buildingNameEn: String = "Seven Stars Residence (G+7)",
    val descriptionBn: String = "আধুনিক সুযোগ-সুবিধাসম্পন্ন একটি নিরাপদ, পরিবেশবান্ধব ও স্মার্ট জি+৭ আবাসিক ভবন।",
    val descriptionEn: String = "A modern, secure, eco-friendly G+7 smart residential apartment building with full utility automation.",
    val address: String = SampleBuildingDefaults.DEFAULT_ADDRESS,
    val googleMapsUrl: String = "https://maps.app.goo.gl/DCQjBzRzDUjcsQeA7?g_st=aw",
    val publicPhone: String = "+880 1700-007700",
    val emergencyPhone: String = "+880 1800-999777",
    val facilities: List<String> = listOf(
        "24/7 CCTV & Smart Security",
        "High-Speed Passenger Lift",
        "Auto-Start Standby Generator",
        "Deep Tube-Well & Filtered Water",
        "Rooftop Botanical Sky Garden",
        "Ground Floor Covered Parking",
        "DESCO & Titas Individual Meters"
    ),
    val showPhotosPublic: Boolean = true,
    val showFacilitiesPublic: Boolean = true,
    val showNoticesPublic: Boolean = true,
    val showMapPublic: Boolean = true,
    val showQrPublic: Boolean = true,
    val currencySymbol: String = "৳",
    val defaultLanguage: String = "bn",
    val userId: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLogEntry(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val summary: String = "",
    val userId: String = "",
    val createdAt: Timestamp? = null
)

object SampleBuildingDefaults {
    const val GOOGLE_MAPS_URL = "https://maps.app.goo.gl/DCQjBzRzDUjcsQeA7?g_st=aw"
    const val BOOTSTRAPPED_ADMIN_EMAIL = "shalekurrahman55@gmail.com"
    const val DEFAULT_ADDRESS = "House: 09, Road: 103, Sector: 01, United City, Madani Avenue, Vatara, Dhaka"
    const val LEGACY_PLACEHOLDER_ADDRESS = "Plot 7, Sky Garden Avenue, Dhaka, Bangladesh"

    fun defaultSettings() = BuildingSettings()

    // Exact G+7 numbering from prompt:
    // Ground Floor, 1st Floor (Rental), 2nd Floor (Rental), 3rd..7th Floor (Private Ownership), Rooftop
    fun defaultSampleFloors(): List<BuildingFloor> = listOf(
        BuildingFloor(
            id = "ground",
            floorNumber = 0L,
            floorLabelEn = "Ground Floor",
            floorLabelBn = "নীচতলা (গ্রাউন্ড)",
            apartmentName = "Lobby, Parking & Utility Room",
            occupancyType = OccupancyType.MANAGEMENT.name,
            ownerName = "Building Management",
            notes = "Parking bays, security desk, generator room, main DESCO & water pump control.",
            sampleData = true
        ),
        BuildingFloor(
            id = "floor_1",
            floorNumber = 1L,
            floorLabelEn = "1st Floor (Actual 2nd Level)",
            floorLabelBn = "১ম তলা (২য় লেভেল)",
            apartmentName = "Unit 1A — Sky Blossom",
            occupancyType = OccupancyType.RENTAL.name,
            ownerName = "Building Owner",
            tenantName = "Sample Tenant (1st Floor)",
            tenantPhone = "+880 1711-000101",
            familyMembers = 4L,
            monthlyRent = 28000.0,
            serviceCharge = 3500.0,
            gasMeterNo = "TITAS-101",
            elecMeterNo = "DESCO-101",
            notes = "SAMPLE DATA: 3-Bedroom Rental Apartment",
            sampleData = true
        ),
        BuildingFloor(
            id = "floor_2",
            floorNumber = 2L,
            floorLabelEn = "2nd Floor (Actual 3rd Level)",
            floorLabelBn = "২য় তলা (৩য় লেভেল)",
            apartmentName = "Unit 2A — Emerald Breeze",
            occupancyType = OccupancyType.RENTAL.name,
            ownerName = "Building Owner",
            tenantName = "Sample Tenant (2nd Floor)",
            tenantPhone = "+880 1711-000202",
            familyMembers = 3L,
            monthlyRent = 29000.0,
            serviceCharge = 3500.0,
            gasMeterNo = "TITAS-202",
            elecMeterNo = "DESCO-202",
            notes = "SAMPLE DATA: 3-Bedroom Rental Apartment",
            sampleData = true
        ),
        BuildingFloor(
            id = "floor_3",
            floorNumber = 3L,
            floorLabelEn = "3rd Floor",
            floorLabelBn = "৩য় তলা",
            apartmentName = "Unit 3A — Owner Suite",
            occupancyType = OccupancyType.OWNER_OCCUPIED.name,
            ownerName = "Private Owner (3A)",
            ownerPhone = "+880 1711-000303",
            familyMembers = 4L,
            monthlyRent = 0.0,
            serviceCharge = 3500.0,
            gasMeterNo = "TITAS-303",
            elecMeterNo = "DESCO-303",
            notes = "SAMPLE DATA: Private Ownership",
            sampleData = true
        ),
        BuildingFloor(
            id = "floor_4",
            floorNumber = 4L,
            floorLabelEn = "4th Floor",
            floorLabelBn = "৪র্থ তলা",
            apartmentName = "Unit 4A — Owner Suite",
            occupancyType = OccupancyType.OWNER_OCCUPIED.name,
            ownerName = "Private Owner (4A)",
            ownerPhone = "+880 1711-000404",
            familyMembers = 5L,
            monthlyRent = 0.0,
            serviceCharge = 3500.0,
            gasMeterNo = "TITAS-404",
            elecMeterNo = "DESCO-404",
            notes = "SAMPLE DATA: Private Ownership",
            sampleData = true
        ),
        BuildingFloor(
            id = "floor_5",
            floorNumber = 5L,
            floorLabelEn = "5th Floor",
            floorLabelBn = "৫ম তলা",
            apartmentName = "Unit 5A — Owner Suite",
            occupancyType = OccupancyType.OWNER_OCCUPIED.name,
            ownerName = "Private Owner (5A)",
            ownerPhone = "+880 1711-000505",
            familyMembers = 4L,
            monthlyRent = 0.0,
            serviceCharge = 3500.0,
            gasMeterNo = "TITAS-505",
            elecMeterNo = "DESCO-505",
            notes = "SAMPLE DATA: Private Ownership",
            sampleData = true
        ),
        BuildingFloor(
            id = "floor_6",
            floorNumber = 6L,
            floorLabelEn = "6th Floor",
            floorLabelBn = "৬ষ্ঠ তলা",
            apartmentName = "Unit 6A — Owner Suite",
            occupancyType = OccupancyType.OWNER_OCCUPIED.name,
            ownerName = "Private Owner (6A)",
            ownerPhone = "+880 1711-000606",
            familyMembers = 3L,
            monthlyRent = 0.0,
            serviceCharge = 3500.0,
            gasMeterNo = "TITAS-606",
            elecMeterNo = "DESCO-606",
            notes = "SAMPLE DATA: Private Ownership",
            sampleData = true
        ),
        BuildingFloor(
            id = "floor_7",
            floorNumber = 7L,
            floorLabelEn = "7th Floor",
            floorLabelBn = "৭ম তলা",
            apartmentName = "Unit 7A — Penthouse",
            occupancyType = OccupancyType.OWNER_OCCUPIED.name,
            ownerName = "Private Owner (7A)",
            ownerPhone = "+880 1711-000707",
            familyMembers = 4L,
            monthlyRent = 0.0,
            serviceCharge = 4000.0,
            gasMeterNo = "TITAS-707",
            elecMeterNo = "DESCO-707",
            notes = "SAMPLE DATA: Private Ownership",
            sampleData = true
        ),
        BuildingFloor(
            id = "rooftop",
            floorNumber = 8L,
            floorLabelEn = "Rooftop",
            floorLabelBn = "ছাদ (রুফটপ)",
            apartmentName = "Sky Garden, Solar & Water Tank",
            occupancyType = OccupancyType.MANAGEMENT.name,
            ownerName = "Building Management",
            notes = "Overhead water reservoir, solar array, community botanical garden.",
            sampleData = true
        )
    )

    fun defaultPublicNotices(): List<AnnouncementItem> = listOf(
        AnnouncementItem(
            id = "sample_pub_1",
            title = "Welcome to Satti Tarar Timir (G+7)",
            titleBn = "সাতটি তারার তিমির ভবনে স্বাগতম",
            body = "24/7 digital security, standby generator, and rooftop botanical garden open for residents.",
            bodyBn = "২৪/৭ ডিজিটাল নিরাপত্তা, অটো জেনারেটর এবং ছাদের সবুজ বাগান বাসিন্দাদের জন্য উন্মুক্ত।",
            category = "General",
            audience = NoticeAudience.PUBLIC.name,
            eventDate = "2026-12-03",
            calendarEvent = false,
            sampleData = true
        ),
        AnnouncementItem(
            id = "sample_pub_2",
            title = "Scheduled Lift & Water Tank Inspection",
            titleBn = "লিফট ও পানির ট্যাংক নিয়মিত পরিদর্শন",
            body = "Monthly preventive checkup on Saturday 10:00 AM - 11:30 AM BST.",
            bodyBn = "আগামী শনিবার সকাল ১০:০০ - ১১:৩০ পর্যন্ত মাসিক রক্ষণাবেক্ষণ কার্যক্রম চলবে।",
            category = "Maintenance",
            audience = NoticeAudience.PUBLIC.name,
            eventDate = "2026-12-05",
            calendarEvent = true,
            sampleData = true
        )
    )
}
