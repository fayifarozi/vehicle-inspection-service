package com.logique.inspection;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;

@QuarkusTest
class VehicleInspectionApiTest {

        private static final String API = "/api/v1";
        private static final List<String> POINT_CODES = List.of(
                        "EXT_FRONT", "EXT_FRONT_RIGHT", "EXT_REAR_RIGHT", "EXT_REAR", "EXT_REAR_LEFT",
                        "EXT_FRONT_LEFT", "EXT_ROOF", "INT_DRIVER_AREA", "INT_FRONT_PASSENGER",
                        "INT_REAR_DRIVER_SIDE", "INT_REAR_PASSENGER_SIDE", "INT_TRUNK", "ENG_STARTUP", "ENG_BAY");

        @Test
        void e1_shouldReturnTwentySeededVehiclesUsingSnakeCase() {
                given()
                                .accept(ContentType.JSON)
                                .when().get(API + "/vehicles")
                                .then()
                                .statusCode(200)
                                .body("success", is(true))
                                .body("data.size()", is(20))
                                .body("data.id", contains(1, 2, 3, 4, 5, 6, 7, 8, 9, 10,
                                                11, 12, 13, 14, 15, 16, 17, 18, 19, 20))
                                .body("data.type", everyItem(is("CAR")))
                                .body("data[0]", hasKey("plate_number"))
                                .body("data[0]", not(hasKey("plateNumber")));
        }

        @Test
        void e2_shouldRejectUnknownVehicle() {
                givenJson(createPayload(9999, uniqueInspector(), true, List.of()))
                                .when().post(API + "/inspections")
                                .then()
                                .statusCode(404)
                                .body("success", is(false))
                                .body("message", is("Vehicle not found"));
        }

        @Test
        void r1_shouldRejectInvalidPointCodeAndCondition() {
                List<Map<String, Object>> items = List.of(
                                item("UNKNOWN_POINT", "GOOD", "", List.of()),
                                item("EXT_FRONT", "BROKEN", "", List.of()));

                givenJson(createPayload(1, uniqueInspector(), true, items))
                                .when().post(API + "/inspections")
                                .then()
                                .statusCode(400)
                                .body("success", is(false))
                                .body("errors.field", hasItem("items[0].point_code"))
                                .body("errors.field", hasItem("items[1].condition"));
        }

        @Test
        void r2_shouldRejectInspectableEnginePointWhenKeyIsUnavailable() {
                List<Map<String, Object>> items = List.of(item("ENG_STARTUP", "GOOD", "", List.of()));

                givenJson(createPayload(2, uniqueInspector(), false, items))
                                .when().post(API + "/inspections")
                                .then()
                                .statusCode(400)
                                .body("success", is(false))
                                .body("errors.field", hasItem("items[0].condition"))
                                .body("errors.reason",
                                                hasItem("ENGINE point must be NOT_INSPECTABLE when has_key is false"));
        }

        @Test
        void r3_shouldRequireNoteForNotInspectableAndPhotoForMajorDamage() {
                List<Map<String, Object>> items = List.of(
                                item("EXT_FRONT", "NOT_INSPECTABLE", "", List.of()),
                                item("EXT_REAR", "MAJOR_DAMAGE", "Major dent", List.of()));

                givenJson(createPayload(3, uniqueInspector(), true, items))
                                .when().post(API + "/inspections")
                                .then()
                                .statusCode(400)
                                .body("success", is(false))
                                .body("errors.field", hasItem("items[0].note"))
                                .body("errors.field", hasItem("items[1].photo_refs"));
        }

        @Test
        void e3_r6_shouldIncrementVersionAndRejectStaleUpdate() {
                String inspector = uniqueInspector();
                long id = createDraft(4, inspector, partialItems());

                Map<String, Object> update = updatePayload(1, inspector + " updated", true, partialItems());
                givenJson(update)
                                .when().put(API + "/inspections/{id}", id)
                                .then()
                                .statusCode(200)
                                .body("data.id", is((int) id))
                                .body("data.version", is(2))
                                .body("data.status", is("DRAFT"));

                givenJson(update)
                                .when().put(API + "/inspections/{id}", id)
                                .then()
                                .statusCode(409)
                                .body("success", is(false))
                                .body("message", is("Version conflict"))
                                .body("errors.field", hasItem("version"));
        }

        @Test
        void r4_shouldRejectSubmissionWhenAnyOfFourteenPointsIsMissing() {
                List<Map<String, Object>> thirteenItems = new ArrayList<>(completeItems());
                String missingCode = (String) thirteenItems.remove(0).get("point_code");
                long id = createDraft(5, uniqueInspector(), thirteenItems);

                givenJson(transition("SUBMITTED"))
                                .when().post(API + "/inspections/{id}/transition", id)
                                .then()
                                .statusCode(400)
                                .body("success", is(false))
                                .body("errors.field", hasItem("items." + missingCode));
        }

        @Test
        void e6_shouldCompleteWorkflowIncrementVersionsAndRejectApprovedUpdate() {
                String inspector = uniqueInspector();
                long id = createDraft(6, inspector, completeItems());

                transitionAndAssert(id, "SUBMITTED", "SUBMITTED", 2);
                transitionAndAssert(id, "RECHECK", "RECHECK", 3);
                transitionAndAssert(id, "SUBMITTED", "SUBMITTED", 4);
                transitionAndAssert(id, "APPROVED", "APPROVED", 5);

                givenJson(updatePayload(5, inspector, true, completeItems()))
                                .when().put(API + "/inspections/{id}", id)
                                .then()
                                .statusCode(409)
                                .body("success", is(false))
                                .body("message", is("Approved inspection is final"))
                                .body("errors.field", hasItem("status"));

                givenJson(transition("RECHECK"))
                                .when().post(API + "/inspections/{id}/transition", id)
                                .then()
                                .statusCode(409)
                                .body("message", is("Illegal transition"));
        }

        @Test
        void e6_shouldRejectIllegalDraftToApprovedTransition() {
                long id = createDraft(7, uniqueInspector(), completeItems());

                givenJson(transition("APPROVED"))
                                .when().post(API + "/inspections/{id}/transition", id)
                                .then()
                                .statusCode(409)
                                .body("success", is(false))
                                .body("errors.field", hasItem("to"));
        }

        @Test
        void e5_shouldFilterByStatusAndVehicleAndPaginate() {
                int vehicleId = 20;
                int before = given()
                                .queryParam("status", "DRAFT")
                                .queryParam("vehicle_id", vehicleId)
                                .queryParam("page", 1)
                                .queryParam("limit", 1)
                                .when().get(API + "/inspections")
                                .then().statusCode(200)
                                .extract().path("data.meta.total");

                createDraft(vehicleId, uniqueInspector(), partialItems());
                createDraft(vehicleId, uniqueInspector(), partialItems());

                given()
                                .queryParam("status", "DRAFT")
                                .queryParam("vehicle_id", vehicleId)
                                .queryParam("page", 1)
                                .queryParam("limit", 1)
                                .when().get(API + "/inspections")
                                .then()
                                .statusCode(200)
                                .body("success", is(true))
                                .body("data.items.size()", is(1))
                                .body("data.items.vehicle_id", everyItem(is(vehicleId)))
                                .body("data.items.status", everyItem(is("DRAFT")))
                                .body("data.meta.page", is(1))
                                .body("data.meta.limit", is(1))
                                .body("data.meta.total", is(before + 2));
        }

        @Test
        void e7_e8_shouldProcessSyncItemsIndependentlyAndKeepDuplicateAuditIdempotent() {
                String deviceId = "test-device-" + UUID.randomUUID();
                String createdClientId = UUID.randomUUID().toString();
                String rejectedClientId = UUID.randomUUID().toString();
                Map<String, Object> valid = syncItem(createdClientId, null, 8, "DRAFT", completeItems(),
                                uniqueInspector());
                Map<String, Object> rejected = syncItem(rejectedClientId, null, 9999, "DRAFT", completeItems(),
                                uniqueInspector());

                Response firstBatch = givenJson(syncBatch(deviceId, List.of(valid, rejected)))
                                .when().post(API + "/inspections/sync")
                                .then()
                                .statusCode(200)
                                .body("success", is(true))
                                .body("data.results[0].result", is("CREATED"))
                                .body("data.results[0].server_version", is(1))
                                .body("data.results[1].result", is("REJECTED"))
                                .body("data.results[1].errors", notNullValue())
                                .extract().response();

                long inspectionId = ((Number) firstBatch.path("data.results[0].inspection_id")).longValue();
                int auditCount = auditCount(inspectionId);

                givenJson(syncBatch(deviceId, List.of(valid)))
                                .when().post(API + "/inspections/sync")
                                .then()
                                .statusCode(200)
                                .body("data.results[0].result", is("DUPLICATE"))
                                .body("data.results[0].inspection_id", is((int) inspectionId));
                org.junit.jupiter.api.Assertions.assertEquals(auditCount, auditCount(inspectionId),
                                "DUPLICATE sync must not append an audit event");

                Map<String, Object> updated = syncItem(createdClientId, 1, 8, "DRAFT", completeItems(),
                                uniqueInspector());
                givenJson(syncBatch(deviceId, List.of(updated)))
                                .when().post(API + "/inspections/sync")
                                .then()
                                .statusCode(200)
                                .body("data.results[0].result", is("UPDATED"))
                                .body("data.results[0].server_version", is(2));

                Map<String, Object> stale = syncItem(createdClientId, 1, 8, "DRAFT", partialItems(), uniqueInspector());
                givenJson(syncBatch(deviceId, List.of(stale)))
                                .when().post(API + "/inspections/sync")
                                .then()
                                .statusCode(200)
                                .body("data.results[0].result", is("CONFLICT"))
                                .body("data.results[0].server_version", is(2))
                                .body("data.results[0].server_status", is("DRAFT"));
        }

        @Test
        void e7_shouldConflictWhenServerStatusIsSubmitted() {
                String clientId = UUID.randomUUID().toString();
                String inspector = uniqueInspector();
                Map<String, Object> draft = syncItem(clientId, null, 9, "DRAFT", completeItems(), inspector);
                long id = ((Number) givenJson(syncBatch("device-" + UUID.randomUUID(), List.of(draft)))
                                .when().post(API + "/inspections/sync")
                                .then().statusCode(200)
                                .extract().path("data.results[0].inspection_id")).longValue();

                transitionAndAssert(id, "SUBMITTED", "SUBMITTED", 2);

                Map<String, Object> changed = syncItem(clientId, 2, 9, "DRAFT", partialItems(), inspector + " changed");
                givenJson(syncBatch("device-" + UUID.randomUUID(), List.of(changed)))
                                .when().post(API + "/inspections/sync")
                                .then()
                                .statusCode(200)
                                .body("data.results[0].result", is("CONFLICT"))
                                .body("data.results[0].server_version", is(2))
                                .body("data.results[0].server_status", is("SUBMITTED"));
        }

        private static io.restassured.specification.RequestSpecification givenJson(Object body) {
                return given().contentType(ContentType.JSON).accept(ContentType.JSON).body(body);
        }

        private static String uniqueInspector() {
                return "integration-" + UUID.randomUUID();
        }

        private static Map<String, Object> createPayload(long vehicleId, String inspector, boolean hasKey,
                        List<Map<String, Object>> items) {
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("vehicle_id", vehicleId);
                payload.put("inspector_name", inspector);
                payload.put("has_key", hasKey);
                payload.put("items", items);
                return payload;
        }

        private static Map<String, Object> updatePayload(int version, String inspector, boolean hasKey,
                        List<Map<String, Object>> items) {
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("version", version);
                payload.put("inspector_name", inspector);
                payload.put("has_key", hasKey);
                payload.put("items", items);
                return payload;
        }

        private static Map<String, Object> item(String pointCode, String condition, String note, List<String> photos) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("point_code", pointCode);
                item.put("condition", condition);
                item.put("note", note);
                item.put("photo_refs", photos);
                return item;
        }

        private static List<Map<String, Object>> partialItems() {
                return List.of(item("EXT_FRONT", "GOOD", "", List.of()));
        }

        private static List<Map<String, Object>> completeItems() {
                return POINT_CODES.stream().map(code -> item(code, "GOOD", "", List.of())).toList();
        }

        private static long createDraft(long vehicleId, String inspector, List<Map<String, Object>> items) {
                Number id = givenJson(createPayload(vehicleId, inspector, true, items))
                                .when().post(API + "/inspections")
                                .then()
                                .statusCode(201)
                                .body("success", is(true))
                                .body("data.version", is(1))
                                .extract().path("data.id");
                return id.longValue();
        }

        private static Map<String, Object> transition(String to) {
                return Map.of("to", to, "actor", uniqueInspector(), "note", "integration test");
        }

        private static void transitionAndAssert(long id, String to, String expectedStatus, int expectedVersion) {
                givenJson(transition(to))
                                .when().post(API + "/inspections/{id}/transition", id)
                                .then()
                                .statusCode(200)
                                .body("data.status", is(expectedStatus))
                                .body("data.version", is(expectedVersion));
        }

        private static Map<String, Object> syncItem(String clientId, Integer baseVersion, long vehicleId,
                        String status, List<Map<String, Object>> items, String inspector) {
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("client_id", clientId);
                payload.put("base_version", baseVersion);
                payload.put("vehicle_id", vehicleId);
                payload.put("inspector_name", inspector);
                payload.put("has_key", true);
                payload.put("status", status);
                payload.put("items", items);
                return payload;
        }

        private static Map<String, Object> syncBatch(String deviceId, List<Map<String, Object>> inspections) {
                return Map.of("device_id", deviceId, "inspections", inspections);
        }

        private static int auditCount(long inspectionId) {
                return given()
                                .when().get(API + "/inspections/{id}/audit", inspectionId)
                                .then()
                                .statusCode(200)
                                .body("success", is(true))
                                .extract().path("data.size()");
        }
}
