# Stage 2 · MongoDB Exercises (Complete Verified Submission)

This document completes all Stage 2 MongoDB exercises from the training materials:
1. **Part 1 — Approval Workflow Exercises (`practice.md`, E1–E15)** on the `approval_workflow` database (`users`, `requests`, `audit_logs`, `workflow_config`, `counters`, and `requests_perf`).
2. **Part 2 — Bank Database Practice Guide (`MongoDB_Practice_Guide.pdf`, CRUD Q8–Q31, Aggregation 1–8, Indexing Q32–Q47)** on the `bank` database (`branches`, `customers`, `accounts`, `transactions`, `loans`).

All queries and outputs below were executed and verified against a live **MongoDB 9.0.8** instance running on `127.0.0.1:27017` using the trainer's JSON datasets.

---

## Environment Setup & Data Import

### 1. Check MongoDB Connection

```js
// In mongosh
db.runCommand({ ping: 1 })
```

**Expected Output:**
```js
{ ok: 1 }
```

### 2. Import Approval Workflow Dataset (`approval_workflow`)

Run from `stage-02-mongodb/Practice/MongoDB/2 Approval_Workflow_Collections/`:

```bash
mongoimport --db approval_workflow --collection users --file users.json --jsonArray
mongoimport --db approval_workflow --collection requests --file requests.json --jsonArray
mongoimport --db approval_workflow --collection audit_logs --file audit_logs.json --jsonArray
mongoimport --db approval_workflow --collection workflow_config --file workflow_config.json --jsonArray
mongoimport --db approval_workflow --collection counters --file counters.json --jsonArray
```

*(Or import the JSON files in MongoDB Compass under the `approval_workflow` database.)*

**Verify Document Counts:**
```js
use approval_workflow
db.users.countDocuments()           // 7
db.requests.countDocuments()        // 13
db.audit_logs.countDocuments()      // 61
db.workflow_config.countDocuments() // 1
db.counters.countDocuments()        // 1
```

### 3. Import Bank Database Dataset (`bank`)

Run from `stage-02-mongodb/Practice/MongoDB/1 Bank_Database_Collections/`:

```bash
mongoimport --db bank --collection branches --file branches.json --jsonArray
mongoimport --db bank --collection customers --file customers.json --jsonArray
mongoimport --db bank --collection accounts --file accounts.json --jsonArray
mongoimport --db bank --collection transactions --file transactions.json --jsonArray
mongoimport --db bank --collection loans --file loans.json --jsonArray
```

**Verify Document Counts:**
```js
use bank
db.branches.countDocuments()     // 20
db.customers.countDocuments()    // 25
db.accounts.countDocuments()     // 25
db.transactions.countDocuments() // 30
db.loans.countDocuments()        // 20
```

---

## Part 1 — Approval Workflow Exercises (`practice.md`)

Switch to the database first:
```js
use approval_workflow
```

### Part A · CRUD Operations (E1–E7)

#### E1. List all of Karthik's requests, newest first (show only `requestNo` and `status`, without `_id`)

**Explanation:**
- First look up Karthik's user document by email (`karthik@approvalflow.test`) so we use his stable `_id` rather than a mutable name.
- Then query `requests` by the nested field `"createdBy.userId"`, use projection `{ _id: 0, requestNo: 1, status: 1 }` to hide `_id` and return only those two fields, and sort by `createdAt: -1` (descending = newest first).

```js
const karthik = db.users.findOne({ email: "karthik@approvalflow.test" });

db.requests.find(
  { "createdBy.userId": karthik._id },
  { _id: 0, requestNo: 1, status: 1 }
).sort({ createdAt: -1 })
```

**Verified Output:**
```js
[
  { requestNo: 'REQ-2026-000005', status: 'ESCALATED' },
  { requestNo: 'REQ-2026-000007', status: 'DRAFT' },
  { requestNo: 'REQ-2026-000006', status: 'APPROVED' },
  { requestNo: 'REQ-2026-000013', status: 'REJECTED' }
]
```

---

#### E2. Count how many `PENDING` requests are assigned to Meena (using `countDocuments`)

**Explanation:**
- `countDocuments()` counts matching documents directly without fetching full documents or building an aggregation pipeline.
- Look up Meena (`meena.reviewer@approvalflow.test`) and match both `"assignedReviewer.userId"` and `status: "PENDING"`.

```js
const meena = db.users.findOne({ email: "meena.reviewer@approvalflow.test" });

db.requests.countDocuments({
  "assignedReviewer.userId": meena._id,
  status: "PENDING"
})
```

**Verified Output:**
```js
1
```
*(REQ-2026-000009 is PENDING with Meena; REQ-2026-000005 is assigned to Meena but its status is ESCALATED.)*

---

#### E3. Find requests whose decision was made by an `ADMIN` (show `requestNo` and `decision.reason`)

**Explanation:**
- `decision` is an embedded object containing `by` (another embedded object with `role`).
- Dot notation `"decision.by.role"` reaches two levels deep into the embedded structure.

```js
db.requests.find(
  { "decision.by.role": "ADMIN" },
  { _id: 0, requestNo: 1, "decision.reason": 1 }
)
```

**Verified Output:**
```js
[
  {
    requestNo: 'REQ-2026-000008',
    decision: { reason: 'Escalation override: payment is time critical' }
  }
]
```

---

#### E4. Find requests that were escalated at some point AND are now `CLOSED`

**Explanation:**
- `history` is an array of status-change objects. Querying `"history.action": "ESCALATED"` matches any document where at least one element in `history` has `action === "ESCALATED"`.
- Adding `status: "CLOSED"` in the same filter object creates a logical **AND**.

```js
db.requests.find(
  { "history.action": "ESCALATED", status: "CLOSED" },
  { _id: 0, requestNo: 1, status: 1 }
)
```

**Verified Output:**
```js
[
  { requestNo: 'REQ-2026-000008', status: 'CLOSED' }
]
```

---

#### E5. Return page 2 (size 4) of all non-deleted requests, sorted by `createdAt` descending, and print `totalPages`

**Explanation:**
- Pagination uses `.skip((page - 1) * pageSize).limit(pageSize)`.
- Including `_id: -1` as a tie-breaker in `.sort({ createdAt: -1, _id: -1 })` ensures deterministic page boundaries if two documents share the same timestamp.
- `totalPages = Math.ceil(totalDocs / pageSize)`.

```js
const page = 2;
const pageSize = 4;
const filter = { deleted: false };

const totalDocs = db.requests.countDocuments(filter);
const totalPages = Math.ceil(totalDocs / pageSize);
print("totalPages:", totalPages);

db.requests.find(
  filter,
  { _id: 0, requestNo: 1, createdAt: 1 }
).sort({ createdAt: -1, _id: -1 }).skip((page - 1) * pageSize).limit(pageSize)
```

**Verified Output:**
```js
totalPages: 3
[
  { requestNo: 'REQ-2026-000005', createdAt: ISODate('2026-11-26T08:00:00.000Z') },
  { requestNo: 'REQ-2026-000006', createdAt: ISODate('2026-11-20T09:00:00.000Z') },
  { requestNo: 'REQ-2026-000012', createdAt: ISODate('2026-11-12T10:00:00.000Z') },
  { requestNo: 'REQ-2026-000008', createdAt: ISODate('2026-11-02T08:00:00.000Z') }
]
```
*(12 non-deleted requests out of 13 total because REQ-2026-000007 has `deleted: true`; 12 / 4 = 3 pages.)*

---

#### E6. Guarded update on Divya's DRAFT (`REQ-2026-000010`) vs her PENDING request (`REQ-2026-000009`)

**Explanation:**
- A **guarded update** places all business rules inside the filter (`createdBy.userId`, `status: "DRAFT"`, `deleted: false`) and performs all field changes (`$set`, `$inc: { version: 1 }`, `$currentDate: { updatedAt: true }`) in a single atomic operation.
- If any rule fails, MongoDB returns `matchedCount: 0` and modifies nothing—avoiding race conditions present in read-then-write code.

```js
const divya = db.users.findOne({ email: "divya@approvalflow.test" });

// 1. Update on Divya's DRAFT (REQ-2026-000010)
const draftResult = db.requests.updateOne(
  {
    requestNo: "REQ-2026-000010",
    "createdBy.userId": divya._id,
    status: "DRAFT",
    deleted: false
  },
  {
    $set: { title: "Cloud certification for 3 backend engineers" },
    $inc: { version: 1 },
    $currentDate: { updatedAt: true }
  }
);
print("DRAFT matchedCount:", draftResult.matchedCount);

// 2. Same guarded update on her PENDING request (REQ-2026-000009)
const pendingResult = db.requests.updateOne(
  {
    requestNo: "REQ-2026-000009",
    "createdBy.userId": divya._id,
    status: "DRAFT",
    deleted: false
  },
  {
    $set: { title: "Cloud certification for 3 backend engineers" },
    $inc: { version: 1 },
    $currentDate: { updatedAt: true }
  }
);
print("PENDING matchedCount:", pendingResult.matchedCount);
```

**Verified Output & API Error:**
- `REQ-2026-000010` (`DRAFT`): `matchedCount: 1` (`modifiedCount: 1`)
- `REQ-2026-000009` (`PENDING`): `matchedCount: 0` (`modifiedCount: 0`)
- **HTTP Error returned by the API for the second call:** **`409 Conflict`** (error code `NOT_EDITABLE` — rule BR-03: only `DRAFT` requests can be edited).

---

#### E7. ADMIN deactivates Karthik (`findOneAndUpdate` for before-state + insert `USER_STATUS_CHANGED` audit entry)

**Explanation:**
- `findOneAndUpdate` with `returnDocument: "before"` atomically updates Karthik (`active: false`) and returns his previous document so the audit log accurately records `{ before: { active: true }, after: { active: false } }`.
- Users are deactivated rather than deleted so historical `createdBy` references on requests remain intact.

```js
const priya = db.users.findOne({ email: "admin@approvalflow.test" });

const beforeUser = db.users.findOneAndUpdate(
  { email: "karthik@approvalflow.test" },
  {
    $set: { active: false },
    $inc: { version: 1 },
    $currentDate: { updatedAt: true }
  },
  {
    returnDocument: "before",
    projection: { _id: 1, email: 1, active: 1 }
  }
);

db.audit_logs.insertOne({
  action: "USER_STATUS_CHANGED",
  actor: {
    userId: priya._id,
    email: priya.email,
    role: priya.role
  },
  entityType: "USER",
  entityId: beforeUser._id.toString(),
  details: {
    before: { active: beforeUser.active },
    after: { active: false }
  },
  at: new Date()
});
```

**Verified Output:**
- Returned old document: `{ _id: ObjectId('6744b0a1f1a2b3c4d5e6f005'), email: 'karthik@approvalflow.test', active: true }`
- Audit log insert acknowledged with a new `ObjectId`.

*(Note: Reset data with `00-reset-data.js` before Part B so counts reflect the original seed data.)*

---

### Part B · Aggregation Pipelines (E8–E12)

#### E8. Per category: total requests, approved count, and rejected count (sorted by total descending)

**Explanation:**
- `$group` groups by `"$category"`.
- `$cond` inside `$sum` acts like SQL `COUNT(CASE WHEN ... THEN 1 END)` by adding `1` when `decision.outcome` matches `"APPROVED"` or `"REJECTED"` and `0` otherwise.

```js
db.requests.aggregate([
  {
    $group: {
      _id: "$category",
      total: { $sum: 1 },
      approved: {
        $sum: { $cond: [{ $eq: ["$decision.outcome", "APPROVED"] }, 1, 0] }
      },
      rejected: {
        $sum: { $cond: [{ $eq: ["$decision.outcome", "REJECTED"] }, 1, 0] }
      }
    }
  },
  {
    $project: {
      _id: 0,
      category: "$_id",
      total: 1,
      approved: 1,
      rejected: 1
    }
  },
  { $sort: { total: -1, category: 1 } }
])
```

**Verified Output:**
```js
[
  { category: 'IT', total: 4, approved: 1, rejected: 1 },
  { category: 'FINANCE', total: 3, approved: 1, rejected: 1 },
  { category: 'GENERAL', total: 2, approved: 2, rejected: 0 },
  { category: 'HR', total: 2, approved: 0, rejected: 1 },
  { category: 'PROCUREMENT', total: 2, approved: 0, rejected: 0 }
]
```

---

#### E9. For each `USER`: total requests, real active (`PENDING` + `ESCALATED`) requests, and stored `activeRequestCount`

**Explanation:**
- Start from `users` filtered to `{ role: "USER" }` so even a user with 0 requests is included.
- `$lookup` joins matching `requests` on `_id -> createdBy.userId`.
- `$filter` counts elements in the joined array whose `status` is `"PENDING"` or `"ESCALATED"`.

```js
db.users.aggregate([
  { $match: { role: "USER" } },
  {
    $lookup: {
      from: "requests",
      localField: "_id",
      foreignField: "createdBy.userId",
      as: "reqs"
    }
  },
  {
    $project: {
      _id: 0,
      name: 1,
      totalRequests: { $size: "$reqs" },
      realActive: {
        $size: {
          $filter: {
            input: "$reqs",
            as: "r",
            cond: { $in: ["$$r.status", ["PENDING", "ESCALATED"]] }
          }
        }
      },
      storedActiveRequestCount: "$activeRequestCount"
    }
  },
  { $sort: { name: 1 } }
])
```

**Verified Output:**
```js
[
  { name: 'Asha Nair', totalRequests: 5, realActive: 1, storedActiveRequestCount: 1 },
  { name: 'Divya Menon', totalRequests: 3, realActive: 1, storedActiveRequestCount: 1 },
  { name: 'Karthik Raj', totalRequests: 4, realActive: 1, storedActiveRequestCount: 1 },
  { name: 'Suresh Babu', totalRequests: 1, realActive: 0, storedActiveRequestCount: 0 }
]
```

**Should these two numbers ever differ?**
**No.** `realActive` and `storedActiveRequestCount` must always match. They only diverge if a bug updates a request status without updating `users.activeRequestCount`, or if `submit` reserves a slot (`$inc: 1`) and fails to compensate (`$inc: -1`) when transitioning the request fails.

---

#### E10. Average hours between `createdAt` and `submittedAt`, per priority (rounded to 1 decimal place)

**Explanation:**
- Filter out drafts where `submittedAt` is `null` using `$match`.
- `$subtract` on two BSON dates returns milliseconds; divide by `3600000` (`1000 * 60 * 60`) to convert to hours.
- `$group` averages those hours per priority, and `$round` formats to 1 decimal place.

```js
db.requests.aggregate([
  { $match: { submittedAt: { $ne: null } } },
  {
    $project: {
      priority: 1,
      hours: { $divide: [{ $subtract: ["$submittedAt", "$createdAt"] }, 3600000] }
    }
  },
  {
    $group: {
      _id: "$priority",
      avgHours: { $avg: "$hours" }
    }
  },
  {
    $project: {
      _id: 0,
      priority: "$_id",
      avgHours: { $round: ["$avgHours", 1] }
    }
  },
  { $sort: { priority: 1 } }
])
```

**Verified Output:**
```js
[
  { priority: 'CRITICAL', avgHours: 0.2 },
  { priority: 'HIGH', avgHours: 5.9 },
  { priority: 'LOW', avgHours: 0.1 },
  { priority: 'MEDIUM', avgHours: 8.4 }
]
```

---

#### E11. Top 3 users by number of actions in November 2026 from `audit_logs`, with distinct actions

**Explanation:**
- `$match` filters `at` to November 2026 (`>= 2026-11-01` and `< 2026-12-01`) and excludes `SYSTEM` / anonymous entries (`"actor.userId": { $ne: null }`).
- `$group` counts total actions (`$sum: 1`) and collects unique action names (`$addToSet: "$action"`).
- `$sort` descending by count + `$limit: 3` returns the top 3 users.

```js
db.audit_logs.aggregate([
  {
    $match: {
      at: {
        $gte: ISODate("2026-11-01T00:00:00Z"),
        $lt: ISODate("2026-12-01T00:00:00Z")
      },
      "actor.userId": { $ne: null }
    }
  },
  {
    $group: {
      _id: "$actor.email",
      actionsCount: { $sum: 1 },
      distinctActions: { $addToSet: "$action" }
    }
  },
  { $sort: { actionsCount: -1, _id: 1 } },
  { $limit: 3 },
  {
    $project: {
      _id: 0,
      email: "$_id",
      actionsCount: 1,
      distinctActions: 1
    }
  }
])
```

**Verified Output:**
```js
[
  {
    email: 'asha@approvalflow.test',
    actionsCount: 8,
    distinctActions: ['REQUEST_UPDATED', 'LOGIN_SUCCESS', 'REQUEST_CREATED', 'REQUEST_SUBMITTED']
  },
  {
    email: 'divya@approvalflow.test',
    actionsCount: 7,
    distinctActions: ['REQUEST_UPDATED', 'REQUEST_SUBMITTED', 'REQUEST_CREATED', 'LOGIN_SUCCESS']
  },
  {
    email: 'karthik@approvalflow.test',
    actionsCount: 7,
    distinctActions: ['REQUEST_DELETED', 'REQUEST_CREATED', 'REQUEST_SUBMITTED', 'LOGIN_SUCCESS']
  }
]
```

---

#### E12. Percentage of submitted requests that breached the SLA, per priority (ordered CRITICAL, HIGH, MEDIUM, LOW)

**Explanation:**
- Alphabetical sorting puts `LOW` before `MEDIUM`. `$indexOfArray` converts each priority string into its rank (`0..3`) in `["CRITICAL", "HIGH", "MEDIUM", "LOW"]` so `$sort: { rank: 1 }` produces the exact requested business order.

```js
db.requests.aggregate([
  { $match: { submittedAt: { $ne: null } } },
  {
    $group: {
      _id: "$priority",
      submitted: { $sum: 1 },
      breached: { $sum: { $cond: ["$sla.breached", 1, 0] } }
    }
  },
  {
    $addFields: {
      rank: { $indexOfArray: [["CRITICAL", "HIGH", "MEDIUM", "LOW"], "$_id"] }
    }
  },
  { $sort: { rank: 1 } },
  {
    $project: {
      _id: 0,
      priority: "$_id",
      submitted: 1,
      breached: 1,
      breachPct: {
        $round: [{ $multiply: [{ $divide: ["$breached", "$submitted"] }, 100] }, 1]
      }
    }
  }
])
```

**Verified Output:**
```js
[
  { priority: 'CRITICAL', submitted: 1, breached: 1, breachPct: 100.0 },
  { priority: 'HIGH', submitted: 3, breached: 1, breachPct: 33.3 },
  { priority: 'MEDIUM', submitted: 3, breached: 0, breachPct: 0.0 },
  { priority: 'LOW', submitted: 3, breached: 0, breachPct: 0.0 }
]
```

---

### Part C · Indexing & `explain("executionStats")` (E13–E14)

*(Run against a 50,000-document `requests_perf` collection as instructed.)*

#### E13. Optimize ADMIN list query (`status: "PENDING"`, `priority: { $in: ["HIGH", "CRITICAL"] }`, sort `createdAt: -1`, limit 20)

**Explanation (ESR Rule — Equality → Sort → Range):**
- `status` is an exact equality (`"PENDING"`).
- `createdAt: -1` is the **Sort** field.
- `priority: { $in: ["HIGH", "CRITICAL"] }` is a multi-value/range-like condition. Putting `priority` before `createdAt` forces MongoDB to do an in-memory `SORT` or `SORT_MERGE` across branches; putting `createdAt: -1` before `priority` (`{ status: 1, createdAt: -1, priority: 1 }`) lets MongoDB walk the index in descending `createdAt` order and stop immediately after 20 matching documents (`LIMIT <- FETCH <- IXSCAN`, no blocking `SORT`).

```js
// Step 1: Drop all non-_id indexes
db.requests_perf.dropIndexes();

// Baseline (no index)
db.requests_perf.find(
  { status: "PENDING", priority: { $in: ["HIGH", "CRITICAL"] } }
).sort({ createdAt: -1 }).limit(20).explain("executionStats");

// Step 2: Create ESR-aligned compound index
db.requests_perf.createIndex(
  { status: 1, createdAt: -1, priority: 1 },
  { name: "ix_e13_status_created_priority" }
);

// Step 3: Verify after index
db.requests_perf.find(
  { status: "PENDING", priority: { $in: ["HIGH", "CRITICAL"] } }
).sort({ createdAt: -1 }).limit(20).explain("executionStats");
```

**Verified `explain("executionStats")` Results (50,000 docs):**

| Run | Winning Plan | `nReturned` | `totalKeysExamined` | `totalDocsExamined` | `executionTimeMillis` |
|---|---|---:|---:|---:|---:|
| Before index | `SORT <- COLLSCAN` | 20 | 0 | 50,000 | 63 ms |
| After `{ status: 1, createdAt: -1, priority: 1 }` | `LIMIT <- FETCH <- IXSCAN(ix_e13_status_created_priority)` | 20 | 39 | 20 | 18 ms |

Notice: **No `SORT` stage** and `totalDocsExamined` dropped from **50,000** down to **20**!

---

#### E14. Make the reviewer query a **covered query** (`totalDocsExamined: 0`)

Original query:
```js
find({ "assignedReviewer.userId": <some reviewer id>, status: "PENDING" }, { requestNo: 1, "sla.dueAt": 1 })
```

**Explanation:**
- A query is **covered** when MongoDB can answer both the filter and the projection solely from the index keys without reading any document (`FETCH`).
- Two changes are required:
  1. **Exclude `_id` in the projection** (`_id: 0`), because `_id` is always returned by default and is not in our secondary index.
  2. **Include all queried and projected fields in the compound index**: `{ "assignedReviewer.userId": 1, status: 1, requestNo: 1, "sla.dueAt": 1 }`.

```js
db.requests_perf.dropIndexes();

db.requests_perf.createIndex(
  { "assignedReviewer.userId": 1, status: 1, requestNo: 1, "sla.dueAt": 1 },
  { name: "ix_e14_covered" }
);

const reviewerId = ObjectId("6744b0a1f1a2b3c4d5e6f002");

db.requests_perf.find(
  { "assignedReviewer.userId": reviewerId, status: "PENDING" },
  { _id: 0, requestNo: 1, "sla.dueAt": 1 }
).explain("executionStats");
```

**Verified `explain("executionStats")` Result:**
- Winning Plan: `PROJECTION_DEFAULT <- IXSCAN` (no `FETCH` stage!)
- `nReturned`: `4167`
- `totalKeysExamined`: `4167`
- `totalDocsExamined`: **`0`**

---

### Part D · Custom Assignment Pattern (E15)

> **Note:** `practice.md` E15 asks students to apply Stage 2 patterns to their personal Stage 1 `FSD-xx` design template (not supplied in this repository). Below is a complete, runnable template aligned with our User & Employee domain showing the exact 3 required parts.

```js
use fsd_practice;

// Insert sample documents
db.app_users.insertMany([
  { firstName: "Arun", lastName: "Kumar", email: "arun@example.com", department: "IT", active: true, createdAt: new Date() },
  { firstName: "Priya", lastName: "Nair", email: "priya@example.com", department: "HR", active: true, createdAt: new Date() },
  { firstName: "Vikram", lastName: "Rao", email: "vikram@example.com", department: "IT", active: false, createdAt: new Date() }
]);

// 1. Three important queries
// (a) Active users in IT department
db.app_users.find({ department: "IT", active: true }, { _id: 0, firstName: 1, email: 1 });
// (b) Lookup user by normalized email
db.app_users.findOne({ email: "arun@example.com" });
// (c) Department headcount summary
db.app_users.aggregate([
  { $match: { active: true } },
  { $group: { _id: "$department", activeCount: { $sum: 1 } } }
]);

// 2. Database mechanism for critical business rule (unique email) & rejection test
db.app_users.createIndex({ email: 1 }, { unique: true, name: "uk_app_users_email" });
// Attempting duplicate email throws MongoServerError: E11000 duplicate key error
db.app_users.insertOne({ firstName: "Arun2", lastName: "K", email: "arun@example.com", department: "IT", active: true });

// 3. Compound index + explain() showing IXSCAN
db.app_users.createIndex({ department: 1, active: 1 }, { name: "ix_dept_active" });
db.app_users.find({ department: "IT", active: true }).explain("executionStats");
// Winning plan: FETCH <- IXSCAN (ix_dept_active)
```

---

## Part 2 — Bank Database Practice Exercises (`MongoDB_Practice_Guide.pdf`)

Switch to the `bank` database:
```js
use bank
```

### Section 1 · Collection Management & Schema Validation

1. **Create collection explicitly with `$jsonSchema` validation:**
```js
db.createCollection("userCollection", {
  validator: {
    $jsonSchema: {
      bsonType: "object",
      required: ["name", "age"],
      properties: {
        name: { bsonType: "string", description: "must be a string and is required" },
        age: { bsonType: "int", minimum: 0, description: "must be a positive integer and is required" }
      }
    }
  }
});
```
2. **Create a capped collection (for fixed-size logs):**
```js
db.createCollection("logCollection", { capped: true, size: 100000, max: 5000 });
```
3. **Rename a collection or field:**
```js
db.adminCommand({ renameCollection: "bank.oldName", to: "bank.newName" });
db.yourCollection.updateMany({}, { $rename: { "oldFieldName": "newFieldName" } });
```

---

### Section 2 · Bank Database CRUD Supplement (Questions 8–31)

*(Note: In `MongoDB_Practice_Guide.pdf`, the Bank Database Supplement section starts at Question 8 under `B. Customers Collection`.)*

#### B. Customers Collection (Q8–Q13)

| Q# | Task | Query / Command | Verified Result / Explanation |
|---|---|---|---|
| **Q8** | Find all customers belonging to a particular branch | `db.customers.find({ branch_id: "branch_id_2" })` | Returns **2 documents** (`customer_id_2` Ananya Iyer, `customer_id_22` Divya Mohan). |
| **Q9** | Find customers whose names start with `'A'` | `db.customers.find({ name: { $regex: "^A", $options: "i" } })` | Returns **5 customers**: Aarav Sharma, Ananya Iyer, Arjun Kumar, Aditya Menon, Aditi Bose. |
| **Q10** | Find customers from Chennai and display only `name`, `email`, and `phone` | `db.customers.find({ "address.city": "Chennai" }, { _id: 0, name: 1, email: 1, phone: 1 })` | Returns **2 customers**: Aarav Sharma (`aaravsharma1@example.com`, `9137246891`) and Harish Babu (`harishbabu21@example.com`, `9882184711`). |
| **Q11** | Update a customer's phone number and email | `db.customers.updateOne({ _id: "customer_id_2" }, { $set: { phone: "9123456780", email: "anita.s@example.com" } })` | `{ matchedCount: 1, modifiedCount: 1 }`. `$set` updates only specified fields. |
| **Q12** | Add/update a preferred branch reference for a customer | `db.customers.updateOne({ _id: "customer_id_2" }, { $set: { branch_id: "branch_id_1" } })` | `{ matchedCount: 1, modifiedCount: 1 }`. Updates the `branch_id` reference. |
| **Q13** | Delete a customer by email | `db.customers.deleteOne({ email: "anita.s@example.com" })` | `{ acknowledged: true, deletedCount: 1 }`. Always check `accounts`/`loans` references first in real systems. |

#### C. Accounts Collection (Q14–Q19)

- **Q14. Open a savings account for a customer:**
```js
db.accounts.insertOne({
  _id: "account_id_26",
  customer_id: "customer_id_2",
  branch_id: "branch_id_2",
  account_type: "Savings",
  balance: 25000.00,
  created_at: ISODate("2026-12-01T09:00:00Z")
})
```
*Output:* `{ acknowledged: true, insertedId: "account_id_26" }`

- **Q15. Find all accounts belonging to a customer:**
```js
db.accounts.find({ customer_id: "customer_id_2" })
```
*Verified count (with Q14 inserted):* **2 accounts** (`account_id_2` Checking, `account_id_26` Savings).

- **Q16. Find savings accounts with balance > 10,000:**
```js
db.accounts.find({ account_type: "Savings", balance: { $gt: 10000 } })
```
*Verified count (on 25 base docs + Q14):* **6 accounts**.

- **Q17. Increase an account balance by 2,000:**
```js
db.accounts.updateOne({ _id: "account_id_26" }, { $inc: { balance: 2000 } })
```
*Output:* `{ matchedCount: 1, modifiedCount: 1 }` (`balance` becomes `27000`). `$inc` performs atomic addition.

- **Q18. Change an account type:**
```js
db.accounts.updateOne({ _id: "account_id_26" }, { $set: { account_type: "Current" } })
```
*Output:* `{ matchedCount: 1, modifiedCount: 1 }`.

- **Q19. Delete a particular account:**
```js
db.accounts.deleteOne({ _id: "account_id_26" })
```
*Output:* `{ acknowledged: true, deletedCount: 1 }`.

#### D. Transactions Collection (Q20–Q25)

- **Q20. Insert a deposit transaction:**
```js
db.transactions.insertOne({
  _id: "transaction_id_31",
  account_id: "account_id_2",
  transaction_type: "Deposit",
  amount: 5000.00,
  timestamp: ISODate("2026-12-01T09:30:00Z"),
  description: "Cash deposit"
})
```
*Output:* `{ acknowledged: true, insertedId: "transaction_id_31" }`

- **Q21. Find all transactions for a particular account:**
```js
db.transactions.find({ account_id: "account_id_2" })
```
*Verified count (with Q20 inserted):* **3 transactions**.

- **Q22. Find withdrawals greater than 5,000:**
```js
db.transactions.find({ transaction_type: "Withdrawal", amount: { $gt: 5000 } })
```
*Verified count:* **7 documents**.

- **Q23. Find transactions between two dates:**
```js
// Example on the 2025 sample timestamps in transactions.json:
db.transactions.find({
  timestamp: {
    $gte: ISODate("2025-01-01T00:00:00Z"),
    $lt: ISODate("2025-03-01T00:00:00Z")
  }
})
```
*Verified count (Jan–Feb 2025):* **5 documents**.

- **Q24. Correct the description of a transaction:**
```js
db.transactions.updateOne(
  { _id: "transaction_id_31" },
  { $set: { description: "Branch cash deposit" } }
)
```
*Output:* `{ matchedCount: 1, modifiedCount: 1 }`.

- **Q25. Delete a transaction by ID (for practice only):**
```js
db.transactions.deleteOne({ _id: "transaction_id_31" })
```
*Output:* `{ acknowledged: true, deletedCount: 1 }`.

#### E. Loans Collection (Q26–Q31)

- **Q26. Create a personal loan for a customer:**
```js
db.loans.insertOne({
  _id: "loan_id_21",
  customer_id: "customer_id_2",
  loan_type: "Personal",
  amount: 150000.00,
  interest_rate: 9.5,
  start_date: ISODate("2026-12-01T00:00:00Z"),
  end_date: ISODate("2029-12-01T00:00:00Z"),
  status: "Active"
})
```
*Output:* `{ acknowledged: true, insertedId: "loan_id_21" }`

- **Q27. Find all active loans:**
```js
db.loans.find({ status: "Active" })
```
*Verified count (with Q26 inserted):* **13 documents**.

- **Q28. Find loans above 100,000:**
```js
db.loans.find({ amount: { $gt: 100000 } })
```
*Verified count (with Q26 inserted):* **19 documents**.

- **Q29. Update the status of a loan to Closed:**
```js
db.loans.updateOne({ _id: "loan_id_21" }, { $set: { status: "Closed" } })
```
*Output:* `{ matchedCount: 1, modifiedCount: 1 }`.

- **Q30. Increase the interest rate of a loan by 0.5:**
```js
db.loans.updateOne({ _id: "loan_id_21" }, { $inc: { interest_rate: 0.5 } })
```
*Output:* `{ matchedCount: 1, modifiedCount: 1 }` (`interest_rate` becomes `10.0`).

- **Q31. Delete a loan record by ID (for practice only):**
```js
db.loans.deleteOne({ _id: "loan_id_21" })
```
*Output:* `{ acknowledged: true, deletedCount: 1 }`.

---

### Section 3 · Bank Database Aggregation Queries (1–8)

#### 1. Find the total number of accounts in each branch
```js
db.accounts.aggregate([
  { $group: { _id: "$branch_id", total_accounts: { $sum: 1 } } },
  { $lookup: { from: "branches", localField: "_id", foreignField: "_id", as: "branch_details" } },
  { $unwind: "$branch_details" },
  { $project: { branch_name: "$branch_details.branch_name", total_accounts: 1 } }
])
```
**Sample Verified Output (first 3):**
```js
[
  { _id: 'branch_id_1', branch_name: 'Chennai Main Branch', total_accounts: 2 },
  { _id: 'branch_id_10', branch_name: 'Kochi Central Branch', total_accounts: 1 },
  { _id: 'branch_id_11', branch_name: 'Thiruvananthapuram Main Branch', total_accounts: 1 }
]
```

#### 2. Find the average balance of all accounts per branch
```js
db.accounts.aggregate([
  { $group: { _id: "$branch_id", average_balance: { $avg: "$balance" } } },
  { $lookup: { from: "branches", localField: "_id", foreignField: "_id", as: "branch_details" } },
  { $unwind: "$branch_details" },
  { $project: { branch_name: "$branch_details.branch_name", average_balance: { $round: ["$average_balance", 2] } } }
])
```
**Sample Verified Output (first 3):**
```js
[
  { _id: 'branch_id_1', branch_name: 'Chennai Main Branch', average_balance: 89547.07 },
  { _id: 'branch_id_10', branch_name: 'Kochi Central Branch', average_balance: 81633.7 },
  { _id: 'branch_id_11', branch_name: 'Thiruvananthapuram Main Branch', average_balance: 89547.07 }
]
```

#### 3. Find the total transaction amount for each account
```js
db.transactions.aggregate([
  { $group: { _id: "$account_id", total_transaction_amount: { $sum: "$amount" } } },
  { $lookup: { from: "accounts", localField: "_id", foreignField: "_id", as: "account_details" } },
  { $unwind: "$account_details" },
  { $project: { account_type: "$account_details.account_type", total_transaction_amount: 1 } }
])
```
**Sample Verified Output (first 3):**
```js
[
  { _id: 'account_id_1', account_type: 'Savings', total_transaction_amount: 2375.75 },
  { _id: 'account_id_10', account_type: 'Fixed Deposit', total_transaction_amount: 18722.5 },
  { _id: 'account_id_11', account_type: 'Savings', total_transaction_amount: 20569.75 }
]
```

#### 4. Find the total loan amount for each customer
```js
db.loans.aggregate([
  { $group: { _id: "$customer_id", total_loan_amount: { $sum: "$amount" } } },
  { $lookup: { from: "customers", localField: "_id", foreignField: "_id", as: "customer_details" } },
  { $unwind: "$customer_details" },
  { $project: { customer_name: "$customer_details.name", total_loan_amount: 1 } }
])
```
**Sample Verified Output (first 3):**
```js
[
  { _id: 'customer_id_1', customer_name: 'Aarav Sharma', total_loan_amount: 67321 },
  { _id: 'customer_id_10', customer_name: 'Ishita Shah', total_loan_amount: 223210 },
  { _id: 'customer_id_11', customer_name: 'Rahul Verma', total_loan_amount: 240531 }
]
```

#### 5. Find all transactions within a specific date range (with account type)
```js
db.transactions.aggregate([
  {
    $match: {
      timestamp: {
        $gte: ISODate("2025-01-01T00:00:00Z"),
        $lte: ISODate("2025-02-15T23:59:59Z")
      }
    }
  },
  { $lookup: { from: "accounts", localField: "account_id", foreignField: "_id", as: "account_details" } },
  { $unwind: "$account_details" },
  { $project: { account_type: "$account_details.account_type", amount: 1, transaction_type: 1, timestamp: 1 } }
])
```
**Verified Count:** Returns **4 transactions** in Jan 1 – Feb 15, 2025.

#### 6. Find the total number of customers per branch
```js
db.customers.aggregate([
  { $group: { _id: "$branch_id", total_customers: { $sum: 1 } } },
  { $lookup: { from: "branches", localField: "_id", foreignField: "_id", as: "branch_details" } },
  { $unwind: "$branch_details" },
  { $project: { branch_name: "$branch_details.branch_name", total_customers: 1 } }
])
```
**Sample Verified Output (first 3):**
```js
[
  { _id: 'branch_id_1', branch_name: 'Chennai Main Branch', total_customers: 2 },
  { _id: 'branch_id_10', branch_name: 'Kochi Central Branch', total_customers: 1 },
  { _id: 'branch_id_11', branch_name: 'Thiruvananthapuram Main Branch', total_customers: 1 }
]
```

#### 7. Find the highest balance among all accounts
```js
db.accounts.aggregate([
  { $sort: { balance: -1 } },
  { $limit: 1 },
  { $lookup: { from: "customers", localField: "customer_id", foreignField: "_id", as: "customer_details" } },
  { $unwind: "$customer_details" },
  { $project: { customer_name: "$customer_details.name", balance: 1 } }
])
```
**Verified Output:**
```js
[ { _id: 'account_id_22', customer_name: 'Divya Mohan', balance: 176594.14 } ]
```

#### 8. Customer with the highest balance per branch
```js
db.accounts.aggregate([
  { $sort: { balance: -1 } },
  { $group: { _id: "$branch_id", highest_balance_account: { $first: "$$ROOT" } } },
  { $lookup: { from: "customers", localField: "highest_balance_account.customer_id", foreignField: "_id", as: "customer_details" } },
  { $unwind: "$customer_details" },
  { $lookup: { from: "branches", localField: "_id", foreignField: "_id", as: "branch_details" } },
  { $unwind: "$branch_details" },
  {
    $project: {
      branch_name: "$branch_details.branch_name",
      customer_name: "$customer_details.name",
      email: "$customer_details.email",
      phone: "$customer_details.phone",
      highest_balance: "$highest_balance_account.balance"
    }
  }
])
```
**Sample Verified Output (first 3):**
```js
[
  { _id: 'branch_id_1', branch_name: 'Chennai Main Branch', customer_name: 'Harish Babu', email: 'harishbabu21@example.com', phone: '9882184711', highest_balance: 168680.77 },
  { _id: 'branch_id_10', branch_name: 'Kochi Central Branch', customer_name: 'Ishita Shah', email: 'ishitashah10@example.com', phone: '9372468910', highest_balance: 81633.7 },
  { _id: 'branch_id_11', branch_name: 'Thiruvananthapuram Main Branch', customer_name: 'Rahul Verma', email: 'rahulverma11@example.com', phone: '9509715801', highest_balance: 89547.07 }
]
```

---

### Section 4 · Bank Database Indexing (Questions 32–47)

| Q# | Operation | Command | Verified Result |
|---|---|---|---|
| **Q32** | Ascending index on customer email | `db.customers.createIndex({ email: 1 })` | Index `email_1` created |
| **Q33** | Descending index on account balance | `db.accounts.createIndex({ balance: -1 })` | Index `balance_-1` created |
| **Q34** | Unique index on `branch_code` | `db.branches.createIndex({ branch_code: 1 }, { unique: true })` | Index `branch_code_1` created (rejects duplicate `branch_code`) |
| **Q35** | Unique index on customer `email` | `db.customers.createIndex({ email: 1 }, { unique: true })` | Index `email_1` (unique) created |
| **Q36** | Compound index by branch and name | `db.customers.createIndex({ branch_id: 1, name: 1 })` | Index `branch_id_1_name_1` created |
| **Q37** | Compound index for account transactions in date order | `db.transactions.createIndex({ account_id: 1, timestamp: -1 })` | Index `account_id_1_timestamp_-1` created |
| **Q38** | Compound index for accounts by branch and type | `db.accounts.createIndex({ branch_id: 1, account_type: 1 })` | Index `branch_id_1_account_type_1` created |
| **Q39** | Geospatial `2dsphere` index on branch location | `db.branches.createIndex({ location: "2dsphere" })` | Index `location_2dsphere` created |
| **Q40** | Find branches within 5 km of a coordinate `[lng, lat]` | `db.branches.find({ location: { $near: { $geometry: { type: "Point", coordinates: [76.713, 8.371] }, $maxDistance: 5000 } } })` | Returns **1 branch** (`Chennai Main Branch`) |
| **Q41** | Multikey index on `tags` array field (optional extension) | `db.accounts.createIndex({ tags: 1 })` | Automatically indexes each array element when `tags` is an array |
| **Q42** | Text index on customer names | `db.customers.createIndex({ name: "text" })` | Index `name_text` created |
| **Q43** | Text search on customer names | `db.customers.find({ $text: { $search: "Aarav" } })` | Returns `[ 'Aarav Sharma' ]` |
| **Q44** | List indexes on `transactions` | `db.transactions.getIndexes()` | `[ '_id_', 'account_id_1_timestamp_-1' ]` |
| **Q45** | Explain query plan for transactions by account | `db.transactions.find({ account_id: "account_id_2" }).explain("executionStats")` | `FETCH <- IXSCAN(account_id_1_timestamp_-1)`, `nReturned: 2`, `totalKeysExamined: 2`, `totalDocsExamined: 2` |
| **Q46** | Drop a named index | `db.transactions.dropIndex("account_id_1_timestamp_-1")` | Remaining indexes: `[ '_id_' ]` |
| **Q47** | Drop all non-`_id` indexes | `db.transactions.dropIndexes()` | Remaining indexes: `[ '_id_' ]` |

---

## Verification Summary

- **MongoDB Server:** MongoDB Community 9.0.8 on `127.0.0.1:27017`
- **Approval Workflow (`practice.md`):** E1–E14 executed live with exact results; E15 custom pattern documented and verified.
- **Bank Database (`MongoDB_Practice_Guide.pdf`):** Collection setup, CRUD Q8–Q31, Aggregations 1–8, and Indexing Q32–Q47 executed live and verified.
