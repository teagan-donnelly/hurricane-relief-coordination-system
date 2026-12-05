package com.model;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.json.simple.JSONArray;
import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;
import org.json.simple.parser.ParseException;

/**
 * Keeps track of drop-off/staging sites, donated supplies and equipment, and
 * distributions to aid requesters. Data is stored in donations.json.
 */
public class DonationManager {
    /** Path used by the running app (relative to the repository root, like the other JSON files). */
    public static final String DONATIONS_JSON =
        "hurricane_relief_system_app/src/main/resources/com/hurricane_relief_system/json/donations.json";
    private static final String DONATIONS_RESOURCE = "/com/hurricane_relief_system/json/donations.json";

    /** Which supply categories / equipment types help with each kind of request. */
    private static final Map<AssistanceType, List<String>> MATCHES = Map.of(
        AssistanceType.PROPERTY_DAMAGE, List.of("chainsaw", "generator", "tarp", "ladder", "cleaning"),
        AssistanceType.FLOOD, List.of("water pump", "dehumidifier", "generator", "cleaning", "water"),
        AssistanceType.FOOD_SUPPLY, List.of("food", "water", "baby"),
        AssistanceType.MEDICAL, List.of("medical", "generator"),
        AssistanceType.MEDICAL_SUPPLIES, List.of("medical", "hygiene"),
        AssistanceType.CHILD_INJURY, List.of("medical", "baby"),
        AssistanceType.PET_INJURY, List.of("pet"),
        AssistanceType.SHELTER, List.of("bedding", "clothing", "hygiene", "tarp"),
        AssistanceType.RESCUE, List.of("boat"),
        AssistanceType.TRANSPORT, List.of("boat"));

    private static DonationManager instance;

    private final String filePath;
    private final List<StagingSite> sites = new ArrayList<>();
    private final List<SupplyDonation> supplies = new ArrayList<>();
    private final List<EquipmentDonation> equipment = new ArrayList<>();
    private final List<DistributionRecord> distributions = new ArrayList<>();
    /** Set when the saved donation data could not be read, so it is never overwritten. */
    private boolean loadFailed;

    /**
     * Creates a manager backed by a specific JSON file (used by tests).
     * @param filePath path of the donations JSON file
     */
    public DonationManager(String filePath) {
        this.filePath = filePath;
        load();
    }

    /** @return the shared manager used by the app */
    public static DonationManager getInstance() {
        if (instance == null) instance = new DonationManager(DONATIONS_JSON);
        return instance;
    }

    // ---------- Queries ----------

    public List<StagingSite> getSites() { return Collections.unmodifiableList(sites); }
    public List<SupplyDonation> getSupplies() { return Collections.unmodifiableList(supplies); }
    public List<EquipmentDonation> getEquipment() { return Collections.unmodifiableList(equipment); }
    public List<DistributionRecord> getDistributions() { return Collections.unmodifiableList(distributions); }

    /**
     * Finds a staging site.
     * @param id site id
     * @return the site, or null
     */
    public StagingSite findSite(UUID id) {
        return sites.stream().filter(s -> s.getId().equals(id)).findFirst().orElse(null);
    }

    /** @return total supply units in stock across every site */
    public int getTotalSupplyUnits() {
        return supplies.stream().mapToInt(SupplyDonation::getQuantity).sum();
    }

    /** @return number of equipment items ready to deploy */
    public long getDeployableEquipmentCount() {
        return equipment.stream().filter(EquipmentDonation::canDeploy).count();
    }

    /** @return number of sites currently taking drop-offs */
    public long getOpenSiteCount() {
        return sites.stream().filter(StagingSite::isAcceptingDonations).count();
    }

    /** @return number of distributions not yet delivered */
    public long getPendingDistributionCount() {
        return distributions.stream().filter(d -> d.getStatus() == DistributionRecord.Status.PENDING).count();
    }

    /** @return supplies at or below their low-stock threshold */
    public List<SupplyDonation> getLowStockSupplies() {
        List<SupplyDonation> low = new ArrayList<>();
        for (SupplyDonation supply : supplies) if (supply.isLowStock()) low.add(supply);
        return low;
    }

    /**
     * Checks whether a supply helps with a request's assistance type.
     * @param supply the supply
     * @param type the request's assistance type
     * @return true if the supply's category or name matches
     */
    public static boolean matches(SupplyDonation supply, AssistanceType type) {
        return matchesText(type, supply.getCategory() + " " + supply.getItemName());
    }

    /**
     * Checks whether equipment helps with a request's assistance type.
     * @param item the equipment
     * @param type the request's assistance type
     * @return true if the equipment type matches
     */
    public static boolean matches(EquipmentDonation item, AssistanceType type) {
        return matchesText(type, item.getEquipmentType());
    }

    private static boolean matchesText(AssistanceType type, String text) {
        if (type == null || text == null) return false;
        String lower = text.toLowerCase(Locale.US);
        return MATCHES.getOrDefault(type, List.of()).stream().anyMatch(lower::contains);
    }

    // ---------- Registration (DE01 / DE02 / DE03) ----------

    /**
     * Registers a material supply donation. Adds to existing stock when the
     * same item, category and unit are already held at the site.
     * @return the stock record that now holds the donation
     */
    public SupplyDonation registerSupply(String itemName, String category, int quantity, String unit,
            UUID siteId, String donorName, String donorContact, LocalDate expirationDate) {
        requireText(itemName, "Item name");
        requireText(category, "Category");
        requireText(unit, "Unit");
        if (quantity <= 0) throw new IllegalArgumentException("Quantity must be at least 1.");
        if (findSite(siteId) == null) throw new IllegalArgumentException("Choose a drop-off site.");
        for (SupplyDonation existing : supplies) {
            if (existing.getSiteId().equals(siteId)
                    && existing.getItemName().equalsIgnoreCase(itemName.trim())
                    && existing.getCategory().equalsIgnoreCase(category)
                    && existing.getUnit().equalsIgnoreCase(unit.trim())) {
                existing.receive(quantity, donorName, donorContact, expirationDate);
                return existing;
            }
        }
        SupplyDonation supply = new SupplyDonation(UUID.randomUUID(), itemName.trim(), category, quantity,
            unit.trim(), siteId, donorName, donorContact, LocalDate.now(), expirationDate,
            Math.max(5, quantity / 5));
        supplies.add(supply);
        return supply;
    }

    /**
     * Registers donated or loaned equipment with its condition and fuel needs.
     * @return the new equipment record
     */
    public EquipmentDonation registerEquipment(String equipmentType, String description,
            EquipmentDonation.Ownership ownership, String ownerName, String ownerContact,
            LocalDate returnBy, EquipmentDonation.Condition condition, String fuelType,
            double fuelGallonsPerDay, String maintenanceNotes, UUID siteId) {
        requireText(equipmentType, "Equipment type");
        requireText(ownerName, "Owner name");
        if (ownership == EquipmentDonation.Ownership.LOANED) {
            requireText(ownerContact, "Owner contact for loaned equipment");
            if (returnBy == null) throw new IllegalArgumentException("Loaned equipment needs a return date.");
            if (returnBy.isBefore(LocalDate.now())) throw new IllegalArgumentException("Return date can't be in the past.");
        }
        if (fuelGallonsPerDay < 0) throw new IllegalArgumentException("Fuel use can't be negative.");
        if (findSite(siteId) == null) throw new IllegalArgumentException("Choose a drop-off site.");
        EquipmentDonation.Condition safeCondition = condition == null ? EquipmentDonation.Condition.READY : condition;
        EquipmentDonation item = new EquipmentDonation(UUID.randomUUID(), equipmentType.trim(),
            description == null ? "" : description.trim(), ownership, ownerName.trim(), ownerContact,
            ownership == EquipmentDonation.Ownership.LOANED ? returnBy : null, safeCondition, fuelType,
            fuelGallonsPerDay, maintenanceNotes, siteId,
            safeCondition == EquipmentDonation.Condition.READY
                ? EquipmentDonation.Status.AVAILABLE : EquipmentDonation.Status.MAINTENANCE,
            null);
        equipment.add(item);
        return item;
    }

    // ---------- Distribution (DE04 / DE07) ----------

    /**
     * Sends supplies to a help request and records the distribution.
     * @return the new distribution record
     */
    public DistributionRecord distributeSupply(SupplyDonation supply, int quantity, HelpRequest request, String notes) {
        if (supply == null) throw new IllegalArgumentException("Choose an item to send.");
        if (request == null) throw new IllegalArgumentException("Choose a help request.");
        supply.remove(quantity);
        DistributionRecord record = new DistributionRecord(UUID.randomUUID(), request.getRequestID(),
            recipientName(request), supply.getId(), supply.getItemName() + " (" + supply.getUnit() + ")",
            quantity, supply.getSiteId(), LocalDateTime.now(), DistributionRecord.Status.PENDING, null, notes, false);
        distributions.add(record);
        return record;
    }

    /**
     * Deploys equipment to a help request and records the distribution.
     * @return the new distribution record
     */
    public DistributionRecord assignEquipment(EquipmentDonation item, HelpRequest request, String notes) {
        if (item == null) throw new IllegalArgumentException("Choose equipment to send.");
        if (request == null) throw new IllegalArgumentException("Choose a help request.");
        item.deploy(request.getRequestID());
        DistributionRecord record = new DistributionRecord(UUID.randomUUID(), request.getRequestID(),
            recipientName(request), item.getId(), item.getDisplayName(), 1, item.getSiteId(),
            LocalDateTime.now(), DistributionRecord.Status.PENDING, null, notes, true);
        distributions.add(record);
        return record;
    }

    private static String recipientName(HelpRequest request) {
        User user = request.getUser();
        if (user == null) return "Unknown requester";
        String name = ((user.getFirstName() == null ? "" : user.getFirstName()) + " "
            + (user.getLastName() == null ? "" : user.getLastName())).trim();
        return name.isEmpty() ? "Unknown requester" : name;
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(field + " is required.");
    }

    // ---------- Persistence ----------

    /**
     * Saves all donation data. Refuses to save if the file could not be loaded,
     * so partly loaded data never replaces the stored records.
     * @return true if the file was written
     */
    @SuppressWarnings("unchecked")
    public boolean save() {
        if (loadFailed) return false;
        JSONObject root = new JSONObject();
        JSONArray siteArray = new JSONArray();
        for (StagingSite site : sites) {
            JSONObject o = new JSONObject();
            o.put("id", site.getId().toString());
            o.put("name", site.getName());
            o.put("streetAddress", site.getStreetAddress());
            o.put("city", site.getCity());
            o.put("state", site.getState());
            o.put("zipcode", site.getZipcode());
            o.put("hours", site.getHours());
            o.put("phone", site.getPhone());
            JSONArray accepts = new JSONArray();
            accepts.addAll(site.getAccepts());
            o.put("accepts", accepts);
            o.put("acceptingDonations", site.isAcceptingDonations());
            o.put("notes", site.getNotes());
            siteArray.add(o);
        }
        JSONArray supplyArray = new JSONArray();
        for (SupplyDonation s : supplies) {
            JSONObject o = new JSONObject();
            o.put("id", s.getId().toString());
            o.put("itemName", s.getItemName());
            o.put("category", s.getCategory());
            o.put("quantity", s.getQuantity());
            o.put("unit", s.getUnit());
            o.put("siteId", s.getSiteId().toString());
            o.put("donorName", s.getDonorName());
            o.put("donorContact", s.getDonorContact());
            o.put("receivedDate", text(s.getReceivedDate()));
            o.put("expirationDate", text(s.getExpirationDate()));
            o.put("lowStockThreshold", s.getLowStockThreshold());
            supplyArray.add(o);
        }
        JSONArray equipmentArray = new JSONArray();
        for (EquipmentDonation e : equipment) {
            JSONObject o = new JSONObject();
            o.put("id", e.getId().toString());
            o.put("equipmentType", e.getEquipmentType());
            o.put("description", e.getDescription());
            o.put("ownership", e.getOwnership().name());
            o.put("ownerName", e.getOwnerName());
            o.put("ownerContact", e.getOwnerContact());
            o.put("returnBy", text(e.getReturnBy()));
            o.put("condition", e.getCondition().name());
            o.put("fuelType", e.getFuelType());
            o.put("fuelGallonsPerDay", e.getFuelGallonsPerDay());
            o.put("maintenanceNotes", e.getMaintenanceNotes());
            o.put("siteId", e.getSiteId().toString());
            o.put("status", e.getStatus().name());
            o.put("assignedRequestId", text(e.getAssignedRequestId()));
            equipmentArray.add(o);
        }
        JSONArray distributionArray = new JSONArray();
        for (DistributionRecord d : distributions) {
            JSONObject o = new JSONObject();
            o.put("id", d.getId().toString());
            o.put("requestId", text(d.getRequestId()));
            o.put("recipientName", d.getRecipientName());
            o.put("itemId", text(d.getItemId()));
            o.put("itemName", d.getItemName());
            o.put("quantity", d.getQuantity());
            o.put("siteId", text(d.getSiteId()));
            o.put("createdAt", text(d.getCreatedAt()));
            o.put("status", d.getStatus().name());
            o.put("deliveredAt", text(d.getDeliveredAt()));
            o.put("notes", d.getNotes());
            o.put("equipment", d.isEquipment());
            distributionArray.add(o);
        }
        root.put("stagingSites", siteArray);
        root.put("supplies", supplyArray);
        root.put("equipment", equipmentArray);
        root.put("distributions", distributionArray);

        String pretty = new GsonBuilder().setPrettyPrinting().serializeNulls().create()
            .toJson(JsonParser.parseString(root.toJSONString()));
        try (FileWriter writer = new FileWriter(filePath, StandardCharsets.UTF_8)) {
            writer.write(pretty);
            return true;
        } catch (IOException exception) {
            System.out.println("Could not save donations: " + exception.getMessage());
            return false;
        }
    }

    private void load() {
        sites.clear();
        supplies.clear();
        equipment.clear();
        distributions.clear();
        try (Reader reader = openReader()) {
            if (reader == null) return;
            JSONObject root = (JSONObject) new JSONParser().parse(reader);
            for (Object item : array(root, "stagingSites")) {
                JSONObject o = (JSONObject) item;
                List<String> accepts = new ArrayList<>();
                for (Object a : array(o, "accepts")) accepts.add(String.valueOf(a));
                sites.add(new StagingSite(uuid(o, "id"), str(o, "name"), str(o, "streetAddress"),
                    str(o, "city"), str(o, "state"), str(o, "zipcode"), str(o, "hours"), str(o, "phone"),
                    accepts, bool(o, "acceptingDonations", true), str(o, "notes")));
            }
            for (Object item : array(root, "supplies")) {
                JSONObject o = (JSONObject) item;
                supplies.add(new SupplyDonation(uuid(o, "id"), str(o, "itemName"), str(o, "category"),
                    (int) num(o, "quantity"), str(o, "unit"), uuid(o, "siteId"), str(o, "donorName"),
                    str(o, "donorContact"), date(o, "receivedDate"), date(o, "expirationDate"),
                    (int) num(o, "lowStockThreshold")));
            }
            for (Object item : array(root, "equipment")) {
                JSONObject o = (JSONObject) item;
                equipment.add(new EquipmentDonation(uuid(o, "id"), str(o, "equipmentType"),
                    str(o, "description"), enumValue(EquipmentDonation.Ownership.class, str(o, "ownership")),
                    str(o, "ownerName"), str(o, "ownerContact"), date(o, "returnBy"),
                    enumValue(EquipmentDonation.Condition.class, str(o, "condition")), str(o, "fuelType"),
                    num(o, "fuelGallonsPerDay"), str(o, "maintenanceNotes"), uuid(o, "siteId"),
                    enumValue(EquipmentDonation.Status.class, str(o, "status")), uuid(o, "assignedRequestId")));
            }
            for (Object item : array(root, "distributions")) {
                JSONObject o = (JSONObject) item;
                distributions.add(new DistributionRecord(uuid(o, "id"), uuid(o, "requestId"),
                    str(o, "recipientName"), uuid(o, "itemId"), str(o, "itemName"), (int) num(o, "quantity"),
                    uuid(o, "siteId"), dateTime(o, "createdAt"),
                    enumValue(DistributionRecord.Status.class, str(o, "status")), dateTime(o, "deliveredAt"),
                    str(o, "notes"), bool(o, "equipment", false)));
            }
        } catch (IOException | ParseException | RuntimeException exception) {
            // RuntimeException also covers bad dates (DateTimeParseException) and missing fields.
            loadFailed = true;
            System.out.println("Could not load donations: " + exception.getMessage());
        }
    }

    /** Reads the working file, falling back to the copy bundled on the classpath. */
    private Reader openReader() throws IOException {
        try {
            return new FileReader(filePath, StandardCharsets.UTF_8);
        } catch (IOException missing) {
            InputStream stream = DonationManager.class.getResourceAsStream(DONATIONS_RESOURCE);
            return stream == null ? null : new InputStreamReader(stream, StandardCharsets.UTF_8);
        }
    }

    // ---------- JSON helpers ----------

    private static JSONArray array(JSONObject o, String key) {
        Object value = o.get(key);
        return value instanceof JSONArray ? (JSONArray) value : new JSONArray();
    }

    private static String str(JSONObject o, String key) {
        Object value = o.get(key);
        return value == null ? null : String.valueOf(value);
    }

    private static double num(JSONObject o, String key) {
        Object value = o.get(key);
        return value instanceof Number ? ((Number) value).doubleValue() : 0;
    }

    private static boolean bool(JSONObject o, String key, boolean fallback) {
        Object value = o.get(key);
        return value instanceof Boolean ? (Boolean) value : fallback;
    }

    private static UUID uuid(JSONObject o, String key) {
        String value = str(o, key);
        return value == null || value.isBlank() ? null : UUID.fromString(value);
    }

    private static LocalDate date(JSONObject o, String key) {
        String value = str(o, key);
        return value == null || value.isBlank() ? null : LocalDate.parse(value);
    }

    private static LocalDateTime dateTime(JSONObject o, String key) {
        String value = str(o, key);
        return value == null || value.isBlank() ? null : LocalDateTime.parse(value);
    }

    private static <E extends Enum<E>> E enumValue(Class<E> type, String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Enum.valueOf(type, value);
        } catch (IllegalArgumentException unknown) {
            return null;
        }
    }

    private static String text(Object value) {
        return value == null ? null : value.toString();
    }
}
