const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uid_001";
const ADMIN_EMAIL = "shalekurrahman55@gmail.com";
const RESIDENT_A_UID = "resident_a_uid";
const RESIDENT_B_UID = "resident_b_uid";
const MANAGER_UID = "manager_uid_001";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function adminDb() {
  return testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();
}

function unverifiedSpoofAdminDb() {
  return testEnv
    .authenticatedContext("spoof_uid", {
      email: ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();
}

function residentDb(uid) {
  return testEnv
    .authenticatedContext(uid, {
      email: `${uid}@example.com`,
      email_verified: true,
    })
    .firestore();
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated visitor: cannot read or write protected Firestore collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("floors").get());
  await assertFails(unauth.collection("residents").get());
  await assertFails(unauth.collection("monthly_bills").get());
  await assertFails(unauth.collection("complaints").get());
  await assertFails(unauth.collection("building_settings").doc("public_info").get());
});

test("Email spoofing attack: unverified email matching admin email is rejected", async () => {
  const spoof = unverifiedSpoofAdminDb();
  await assertFails(spoof.collection("floors").get());
  await assertFails(spoof.collection("audit_logs").get());
});

test("User profile RBAC: resident cannot self-assign SUPER_ADMIN role or escalate on update", async () => {
  const dbA = residentDb(RESIDENT_A_UID);
  const now = new Date(Date.now() - 1000);

  // Attempting to register as SUPER_ADMIN must fail
  await assertFails(
    dbA.collection("users").doc(RESIDENT_A_UID).set({
      userId: RESIDENT_A_UID,
      email: "a@example.com",
      displayName: "Resident A",
      role: "SUPER_ADMIN",
      language: "bn",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Registering as RESIDENT succeeds
  await assertSucceeds(
    dbA.collection("users").doc(RESIDENT_A_UID).set({
      userId: RESIDENT_A_UID,
      email: "a@example.com",
      displayName: "Resident A",
      role: "RESIDENT",
      language: "bn",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Shadow update / role escalation must fail
  await assertFails(
    dbA.collection("users").doc(RESIDENT_A_UID).update({
      role: "SUPER_ADMIN",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Allowed profile update (displayName, phone, language) succeeds
  await assertSucceeds(
    dbA.collection("users").doc(RESIDENT_A_UID).update({
      phone: "01711000000",
      language: "en",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("G+7 Floors & Monthly Bills: Admin full CRUD; Resident isolated to own unit", async () => {
  const admin = adminDb();
  const dbA = residentDb(RESIDENT_A_UID);
  const dbB = residentDb(RESIDENT_B_UID);
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    admin.collection("floors").doc("floor_1").set({
      floorNumber: 1,
      floorLabelEn: "1st Floor",
      floorLabelBn: "১ম তলা",
      apartmentName: "Apt 1A",
      occupancyType: "RENTAL",
      ownerName: "Owner X",
      ownerPhone: "01700000001",
      tenantName: "Resident A",
      tenantPhone: "01700000002",
      familyMembers: 4,
      monthlyRent: 28000,
      serviceCharge: 3500,
      notes: "Rental unit",
      residentUid: RESIDENT_A_UID,
      gasMeterNo: "GM-101",
      elecMeterNo: "DESCO-101",
      userId: ADMIN_UID,
      authorizedUids: [ADMIN_UID],
      sampleData: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    admin.collection("monthly_bills").doc("bill_2026_12_floor_1").set({
      monthKey: "2026-12",
      floorId: "floor_1",
      apartmentNo: "Apt 1A",
      residentUid: RESIDENT_A_UID,
      rentAmount: 28000,
      serviceCharge: 3500,
      additionalCharges: 0,
      gasMeterNo: "GM-101",
      gasPrevReading: 100,
      gasCurrReading: 145,
      gasConsumption: 45,
      gasLoadingQty: 1,
      gasLoadingAmount: 1080,
      gasBill: 1080,
      elecMeterNo: "DESCO-101",
      elecPrevReading: 1200,
      elecCurrReading: 1450,
      elecConsumption: 250,
      elecBill: 2250,
      garbageFee: 300,
      waterBill: 700,
      cleaningFee: 400,
      maintenanceFee: 500,
      otherCharges: 0,
      totalBill: 36730,
      paidAmount: 30000,
      outstandingAmount: 6730,
      paymentStatus: "PARTIAL",
      paymentMethod: "bKash",
      paymentDate: "2026-12-03",
      notes: "Partial payment received",
      userId: ADMIN_UID,
      authorizedUids: [ADMIN_UID],
      sampleData: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Resident A can query their own bills
  await assertSucceeds(
    dbA.collection("monthly_bills").where("residentUid", "==", RESIDENT_A_UID).get()
  );

  // Unfiltered bill query by Resident A must fail
  await assertFails(dbA.collection("monthly_bills").get());

  // Resident B cannot read Resident A's bill or floor
  await assertFails(dbB.collection("monthly_bills").doc("bill_2026_12_floor_1").get());
  await assertFails(dbB.collection("floors").doc("floor_1").get());

  // Resident A cannot modify their own bill
  await assertFails(
    dbA.collection("monthly_bills").doc("bill_2026_12_floor_1").update({
      paidAmount: 36730,
      outstandingAmount: 0,
      paymentStatus: "PAID",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Complaints & Suggestions: Resident submits own complaint; Admin responds and updates status", async () => {
  const admin = adminDb();
  const dbA = residentDb(RESIDENT_A_UID);
  const dbB = residentDb(RESIDENT_B_UID);
  const now = new Date(Date.now() - 2000);

  // Resident A cannot inject adminResponse on create
  await assertFails(
    dbA.collection("complaints").doc("comp_bad").set({
      recordType: "COMPLAINT",
      residentUid: RESIDENT_A_UID,
      residentName: "Resident A",
      floorId: "floor_1",
      apartmentNo: "Apt 1A",
      mobile: "01700000002",
      title: "Lift issue",
      category: "Lift",
      description: "Lift door squeaks",
      status: "SUBMITTED",
      submissionDate: "2026-12-03",
      adminResponse: "Spoofed admin reply",
      userId: RESIDENT_A_UID,
      authorizedUids: [ADMIN_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid complaint creation by Resident A
  await assertSucceeds(
    dbA.collection("complaints").doc("comp_1").set({
      recordType: "COMPLAINT",
      residentUid: RESIDENT_A_UID,
      residentName: "Resident A",
      floorId: "floor_1",
      apartmentNo: "Apt 1A",
      mobile: "01700000002",
      title: "Lift issue",
      category: "Lift",
      description: "Lift door squeaks on 1st floor",
      attachmentUris: [],
      status: "SUBMITTED",
      submissionDate: "2026-12-03",
      userId: RESIDENT_A_UID,
      authorizedUids: [ADMIN_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Resident B cannot read Resident A's complaint
  await assertFails(dbB.collection("complaints").doc("comp_1").get());

  // Admin updates status and adds response
  await assertSucceeds(
    admin.collection("complaints").doc("comp_1").update({
      status: "IN_PROGRESS",
      assignedStaff: "Technician Karim",
      adminResponse: "Technician assigned today.",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Once IN_PROGRESS, Resident A cannot edit complaint fields
  await assertFails(
    dbA.collection("complaints").doc("comp_1").update({
      title: "Altered after review",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Announcements & Audit Logs: Resident reads PUBLIC/RESIDENTS notices; Audit Logs are immutable", async () => {
  const admin = adminDb();
  const dbA = residentDb(RESIDENT_A_UID);
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    admin.collection("announcements").doc("ann_1").set({
      title: "Water Tank Cleaning",
      titleBn: "পানির ট্যাংক পরিষ্কার",
      body: "Tomorrow 10 AM",
      bodyBn: "আগামীকাল সকাল ১০টায়",
      category: "Water",
      audience: "RESIDENTS",
      eventDate: "2026-12-04",
      calendarEvent: true,
      userId: ADMIN_UID,
      authorizedUids: [ADMIN_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    admin.collection("announcements").doc("ann_admin").set({
      title: "Internal Staff Note",
      titleBn: "অভ্যন্তরীণ নোট",
      body: "Admin only",
      bodyBn: "শুধুমাত্র এডমিন",
      category: "Admin",
      audience: "ADMIN",
      eventDate: "2026-12-04",
      calendarEvent: false,
      userId: ADMIN_UID,
      authorizedUids: [ADMIN_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Resident query filtered by audience succeeds; ADMIN-only fails
  await assertSucceeds(
    dbA.collection("announcements").where("audience", "in", ["PUBLIC", "RESIDENTS"]).get()
  );
  await assertFails(dbA.collection("announcements").doc("ann_admin").get());

  // Audit logs: admin can create, nobody can update or delete
  await assertSucceeds(
    admin.collection("audit_logs").doc("log_1").set({
      actorUid: ADMIN_UID,
      actorEmail: ADMIN_EMAIL,
      action: "CREATE_BILL",
      entityType: "monthly_bills",
      entityId: "bill_2026_12_floor_1",
      summary: "Generated Dec 2026 bill for Apt 1A",
      userId: ADMIN_UID,
      createdAt: now,
    })
  );
  await assertFails(
    admin.collection("audit_logs").doc("log_1").update({ summary: "Tampered" })
  );
  await assertFails(admin.collection("audit_logs").doc("log_1").delete());
});

test("Admin Invites: Super Admin invites new Gmail; invited user claims SUPER_ADMIN and updates building_settings; uninvited user fails", async () => {
  const admin = adminDb();
  const newAdminUid = "new_admin_uid_007";
  const newAdminEmail = "newadmin@gmail.com";
  const inviteId = "newadmin_gmail_com";
  const newAdminCtx = testEnv.authenticatedContext(newAdminUid, {
    email: newAdminEmail,
    email_verified: true,
  });
  const newAdmin = newAdminCtx.firestore();
  const dbA = residentDb(RESIDENT_A_UID);
  const now = new Date(Date.now() - 2000);

  // Resident cannot create admin invite
  await assertFails(
    dbA.collection("admin_invites").doc("hacker_gmail_com").set({
      email: "hacker@gmail.com",
      role: "SUPER_ADMIN",
      userId: RESIDENT_A_UID,
      authorizedUids: [RESIDENT_A_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bootstrapped Super Admin adds newadmin@gmail.com as SUPER_ADMIN
  await assertSucceeds(
    admin.collection("admin_invites").doc(inviteId).set({
      email: newAdminEmail,
      role: "SUPER_ADMIN",
      userId: ADMIN_UID,
      authorizedUids: [ADMIN_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Resident A still cannot read newadmin's invite
  await assertFails(dbA.collection("admin_invites").doc(inviteId).get());

  // Invited user can read their own invite
  await assertSucceeds(newAdmin.collection("admin_invites").doc(inviteId).get());

  // Invited user can claim SUPER_ADMIN in users and admins
  await assertSucceeds(
    newAdmin.collection("users").doc(newAdminUid).set({
      userId: newAdminUid,
      email: newAdminEmail,
      displayName: "New Admin",
      role: "SUPER_ADMIN",
      language: "bn",
      assignedFloorId: "",
      assignedApartmentId: "",
      phone: "",
      permissions: ["ALL"],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    newAdmin.collection("admins").doc(newAdminUid).set({
      userId: newAdminUid,
      email: newAdminEmail,
      role: "SUPER_ADMIN",
      permissions: ["ALL"],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Promoted new admin can save building_settings
  await assertSucceeds(
    newAdmin.collection("building_settings").doc("public_info").set({
      buildingNameBn: "সাতটি তারার তিমির",
      buildingNameEn: "Seven Stars",
      descriptionBn: "আবাসিক ভবন",
      descriptionEn: "Residential Building",
      address: "House 10, Road 5, Dhaka",
      googleMapsUrl: "https://maps.app.goo.gl/DCQjBzRzDUjcsQeA7?g_st=aw",
      publicPhone: "+880 1700-007700",
      emergencyPhone: "+880 1800-999777",
      facilities: ["CCTV", "Lift"],
      showPhotosPublic: true,
      showFacilitiesPublic: true,
      showNoticesPublic: true,
      showMapPublic: true,
      showQrPublic: true,
      currencySymbol: "৳",
      defaultLanguage: "bn",
      userId: newAdminUid,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Promoted new admin can list users, admin_invites, and audit_logs
  await assertSucceeds(newAdmin.collection("users").get());
  await assertSucceeds(newAdmin.collection("admin_invites").get());
  await assertSucceeds(newAdmin.collection("audit_logs").get());
});

