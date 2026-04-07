package hoi;

import jakarta.xml.bind.JAXBElement;
import jakarta.xml.bind.annotation.*;
import javax.xml.namespace.QName;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@XmlAccessorType(XmlAccessType.FIELD)
public class Person {
    @XmlAttribute(name = "id")
    @XmlID
    private String id;

    @XmlAttribute(name = "name")
    private String fullName;

    @XmlElement(name = "gender")
    private String genderStr;

    @XmlElement(name = "children-number")
    private ValueWrapper childrenNumber;

    @XmlElement(name = "siblings-number")
    private ValueWrapper siblingsNumber;

    @XmlTransient
    private Gender gender = Gender.UNKNOWN;
    
    @XmlTransient
    private String spouseId;
    @XmlTransient
    private final Set<String> parents = new HashSet<>();
    @XmlTransient
    private final Set<String> children = new HashSet<>();
    @XmlTransient
    private final Set<String> siblings = new HashSet<>();
    
    @XmlTransient
    private final List<String> parentNames = new ArrayList<>();
    @XmlTransient
    private final List<String> childrenNames = new ArrayList<>();
    @XmlTransient
    private final List<String> siblingNames = new ArrayList<>();
    @XmlTransient
    private String spouseName;

    @XmlTransient
    private final List<Gender> genderHints = new ArrayList<>();

    @XmlTransient
    private String firstName;
    @XmlTransient
    private String lastName;

    @XmlElementRefs({
        @XmlElementRef(name = "spouse", type = JAXBElement.class, required = false),
        @XmlElementRef(name = "husband", type = JAXBElement.class, required = false),
        @XmlElementRef(name = "wife", type = JAXBElement.class, required = false),
        @XmlElementRef(name = "parent", type = JAXBElement.class, required = false),
        @XmlElementRef(name = "father", type = JAXBElement.class, required = false),
        @XmlElementRef(name = "mother", type = JAXBElement.class, required = false),
        @XmlElementRef(name = "child", type = JAXBElement.class, required = false),
        @XmlElementRef(name = "son", type = JAXBElement.class, required = false),
        @XmlElementRef(name = "daughter", type = JAXBElement.class, required = false),
        @XmlElementRef(name = "sibling", type = JAXBElement.class, required = false),
        @XmlElementRef(name = "brother", type = JAXBElement.class, required = false),
        @XmlElementRef(name = "sister", type = JAXBElement.class, required = false)
    })
    private List<JAXBElement<Relation>> relations = new ArrayList<>();

    public Person() {}
    public Person(String id) { this.id = id; }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static class ValueWrapper {
        @XmlAttribute(name = "value")
        private String value;
        public ValueWrapper() {}
        public ValueWrapper(String v) { this.value = v; }
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static class Relation {
        @XmlAttribute(name = "ref")
        @XmlIDREF
        private Person person;

        public Relation() {}
        public Relation(Person person) {
            this.person = person;
        }
    }

    @XmlTransient
    private Integer expectedChildrenCount;
    @XmlTransient
    private Integer expectedSiblingsCount;

    public Integer getExpectedChildrenCount() { return expectedChildrenCount; }
    public void setExpectedChildrenCount(Integer expectedChildrenCount) { this.expectedChildrenCount = expectedChildrenCount; }
    public Integer getExpectedSiblingsCount() { return expectedSiblingsCount; }
    public void setExpectedSiblingsCount(Integer expectedSiblingsCount) { this.expectedSiblingsCount = expectedSiblingsCount; }

    public void merge(Person other) {
        if (this.firstName == null) this.firstName = other.firstName;
        if (this.lastName == null) this.lastName = other.lastName;
        if (this.gender == Gender.UNKNOWN) this.gender = other.gender;
        if (this.spouseId == null) this.spouseId = other.spouseId;
        if (this.spouseName == null) this.spouseName = other.spouseName;
        
        if (this.expectedChildrenCount == null) this.expectedChildrenCount = other.expectedChildrenCount;
        if (this.expectedSiblingsCount == null) this.expectedSiblingsCount = other.expectedSiblingsCount;

        this.parents.addAll(other.parents);
        this.children.addAll(other.children);
        this.siblings.addAll(other.siblings);
        
        this.parentNames.addAll(other.parentNames);
        this.childrenNames.addAll(other.childrenNames);
        this.siblingNames.addAll(other.siblingNames);
        
        this.genderHints.addAll(other.genderHints);
    }

    public void addGenderHint(Gender hint) {
        if (hint != Gender.UNKNOWN) {
            genderHints.add(hint);
        }
    }

    public void determineGender() {
        if (this.gender != Gender.UNKNOWN) return;
        if (genderHints.isEmpty()) return;
        
        long maleCount = genderHints.stream().filter(g -> g == Gender.MALE).count();
        long femaleCount = genderHints.stream().filter(g -> g == Gender.FEMALE).count();
        
        if (maleCount > femaleCount) this.gender = Gender.MALE;
        else if (femaleCount > maleCount) this.gender = Gender.FEMALE;
    }

    public void prepareForMarshalling(java.util.Map<String, Person> registry) {
        if (this.gender != Gender.UNKNOWN) {
            this.genderStr = this.gender.name();
        }
        this.fullName = ((firstName != null ? firstName : "") + " " + (lastName != null ? lastName : "")).trim();
        if (this.fullName.isEmpty()) this.fullName = null;

        this.childrenNumber = new ValueWrapper(String.valueOf(children.size()));
        this.siblingsNumber = new ValueWrapper(String.valueOf(siblings.size()));

        this.relations.clear();
        
        // Spouse
        if (spouseId != null && registry.containsKey(spouseId)) {
            Person s = registry.get(spouseId);
            String tag = "spouse";
            if (s.getGender() == Gender.MALE) tag = "husband";
            else if (s.getGender() == Gender.FEMALE) tag = "wife";
            relations.add(createRelationElement(tag, s));
        }

        // Parents
        for (String pid : parents) {
            if (registry.containsKey(pid)) {
                Person p = registry.get(pid);
                String tag = "parent";
                if (p.getGender() == Gender.MALE) tag = "father";
                else if (p.getGender() == Gender.FEMALE) tag = "mother";
                relations.add(createRelationElement(tag, p));
            }
        }

        // Children
        for (String cid : children) {
            if (registry.containsKey(cid)) {
                Person c = registry.get(cid);
                String tag = "child";
                if (c.getGender() == Gender.MALE) tag = "son";
                else if (c.getGender() == Gender.FEMALE) tag = "daughter";
                relations.add(createRelationElement(tag, c));
            }
        }

        // Siblings
        for (String sid : siblings) {
            if (registry.containsKey(sid)) {
                Person s = registry.get(sid);
                String tag = "sibling";
                if (s.getGender() == Gender.MALE) tag = "brother";
                else if (s.getGender() == Gender.FEMALE) tag = "sister";
                relations.add(createRelationElement(tag, s));
            }
        }
    }

    private static final ObjectFactory FACTORY = new ObjectFactory();

    private JAXBElement<Relation> createRelationElement(String tag, Person target) {
        Relation rel = new Relation(target);
        return switch (tag) {
            case "spouse" -> FACTORY.createSpouse(rel);
            case "husband" -> FACTORY.createHusband(rel);
            case "wife" -> FACTORY.createWife(rel);
            case "parent" -> FACTORY.createParent(rel);
            case "father" -> FACTORY.createFather(rel);
            case "mother" -> FACTORY.createMother(rel);
            case "child" -> FACTORY.createChild(rel);
            case "son" -> FACTORY.createSon(rel);
            case "daughter" -> FACTORY.createDaughter(rel);
            case "sibling" -> FACTORY.createSibling(rel);
            case "brother" -> FACTORY.createBrother(rel);
            case "sister" -> FACTORY.createSister(rel);
            default -> new JAXBElement<>(new QName(tag), Relation.class, rel);
        };
    }

    // Getters and Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }
    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }
    public Gender getGender() { return gender; }
    public void setGender(Gender gender) { this.gender = gender; }
    public String getSpouseId() { return spouseId; }
    public void setSpouseId(String spouseId) { this.spouseId = spouseId; }
    public Set<String> getParents() { return parents; }
    public Set<String> getChildren() { return children; }
    public Set<String> getSiblings() { return siblings; }
    public List<String> getParentNames() { return parentNames; }
    public List<String> getChildrenNames() { return childrenNames; }
    public List<String> getSiblingNames() { return siblingNames; }
    public String getSpouseName() { return spouseName; }
    public void setSpouseName(String spouseName) { this.spouseName = spouseName; }
}
