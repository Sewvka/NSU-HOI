package hoi;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DataEnricher {
    private final Map<String, Person> people = new HashMap<>();
    private final Map<String, String> nameToIdMap = new HashMap<>();
    private final Map<String, List<Person>> fragmentsById;
    private final Map<String, List<Person>> fragmentsByName;

    public DataEnricher(Map<String, List<Person>> fragmentsById, Map<String, List<Person>> fragmentsByName) {
        this.fragmentsById = fragmentsById;
        this.fragmentsByName = fragmentsByName;
    }

    public Map<String, Person> enrich() {
        // 1. Initialize people by IDs
        for (String id : fragmentsById.keySet()) {
            people.put(id, new Person(id));
        }

        // 2. Merge fragments by ID
        for (String id : fragmentsById.keySet()) {
            Person target = people.get(id);
            for (Person fragment : fragmentsById.get(id)) {
                target.merge(fragment);
            }
            
            // Build name index for ID-based people
            String nameKey = getNameKey(target.getFirstName(), target.getLastName());
            if (nameKey != null) {
                nameToIdMap.putIfAbsent(nameKey, id);
            }
        }

        // 3. Merge fragments by Name into ID-based people
        for (String id : people.keySet()) {
            Person target = people.get(id);
            String nameKey = getNameKey(target.getFirstName(), target.getLastName());
            if (nameKey != null && fragmentsByName.containsKey(nameKey)) {
                for (Person fragment : fragmentsByName.get(nameKey)) {
                    target.merge(fragment);
                }
            }
        }

        // 4. Mutual linking and Relation-based Gender hints
        for (Person p : people.values()) {
            processRelations(p);
        }

        // 5. Final Gender determination
        for (Person p : people.values()) {
            p.determineGender();
            sanitize(p);
            validate(p);
        }

        return people;
    }

    private void validate(Person p) {
        if (p.getExpectedChildrenCount() != null) {
            if (p.getChildren().size() != p.getExpectedChildrenCount()) {
                System.err.printf("Validation warning for %s (%s): expected %d children, found %d%n",
                        p.getId(), p.getFirstName() + " " + p.getLastName(),
                        p.getExpectedChildrenCount(), p.getChildren().size());
            }
        }
        if (p.getExpectedSiblingsCount() != null) {
            if (p.getSiblings().size() != p.getExpectedSiblingsCount()) {
                System.err.printf("Validation warning for %s (%s): expected %d siblings, found %d%n",
                        p.getId(), p.getFirstName() + " " + p.getLastName(),
                        p.getExpectedSiblingsCount(), p.getSiblings().size());
            }
        }
    }

    private void sanitize(Person p) {
        p.getParents().remove(p.getId());
        p.getChildren().remove(p.getId());
        p.getSiblings().remove(p.getId());
        
        p.getParents().remove("UNKNOWN");
        p.getParents().remove("NONE");
        p.getChildren().remove("UNKNOWN");
        p.getChildren().remove("NONE");
        p.getSiblings().remove("UNKNOWN");
        p.getSiblings().remove("NONE");
        
        if ("UNKNOWN".equalsIgnoreCase(p.getSpouseId()) || "NONE".equalsIgnoreCase(p.getSpouseId())) {
            p.setSpouseId(null);
        }
    }

    private void processRelations(Person p) {
        // Spouse
        String spouseId = resolve(p.getSpouseId(), p.getSpouseName());
        if (spouseId != null) {
            p.setSpouseId(spouseId);
            Person spouse = people.get(spouseId);
            if (spouse != null) {
                spouse.setSpouseId(p.getId());
                // If we know p's gender, it's a hint for spouse and vice versa
                // (Though this is more complex, we'll keep it simple for now)
            }
        }

        // Parents -> Children linking
        for (String parentId : p.getParents()) {
            Person parent = people.get(parentId);
            if (parent != null) parent.getChildren().add(p.getId());
        }
        for (String parentName : p.getParentNames()) {
            String parentId = resolve(null, parentName);
            if (parentId != null) {
                p.getParents().add(parentId);
                Person parent = people.get(parentId);
                if (parent != null) parent.getChildren().add(p.getId());
            }
        }

        // Children -> Parents linking
        for (String childId : p.getChildren()) {
            Person child = people.get(childId);
            if (child != null) child.getParents().add(p.getId());
        }
        for (String childName : p.getChildrenNames()) {
            String childId = resolve(null, childName);
            if (childId != null) {
                p.getChildren().add(childId);
                Person child = people.get(childId);
                if (child != null) child.getParents().add(p.getId());
            }
        }

        // Siblings (bidirectional)
        for (String siblingId : p.getSiblings()) {
            Person sibling = people.get(siblingId);
            if (sibling != null) sibling.getSiblings().add(p.getId());
        }
        for (String siblingName : p.getSiblingNames()) {
            String siblingId = resolve(null, siblingName);
            if (siblingId != null) {
                p.getSiblings().add(siblingId);
                Person sibling = people.get(siblingId);
                if (sibling != null) sibling.getSiblings().add(p.getId());
            }
        }
    }

    private String resolve(String id, String name) {
        if (id != null && people.containsKey(id)) return id;
        if (name != null) {
            String key = normalize(name).toLowerCase();
            return nameToIdMap.get(key);
        }
        return null;
    }

    private String getNameKey(String first, String last) {
        if (first == null && last == null) return null;
        return (normalize(first) + " " + normalize(last)).trim().toLowerCase();
    }

    private String normalize(String s) {
        if (s == null) return "";
        return s.trim().replaceAll("\\s+", " ");
    }
}
