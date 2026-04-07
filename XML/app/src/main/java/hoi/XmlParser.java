package hoi;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class XmlParser {
    private final Map<String, List<Person>> fragmentsById = new HashMap<>();
    private final Map<String, List<Person>> fragmentsByName = new HashMap<>();

    public Map<String, List<Person>> getFragmentsById() { return fragmentsById; }
    public Map<String, List<Person>> getFragmentsByName() { return fragmentsByName; }

    public void parse(String filePath) throws IOException, XMLStreamException {
        XMLInputFactory factory = XMLInputFactory.newInstance();
        try (FileInputStream fis = new FileInputStream(filePath)) {
            XMLStreamReader reader = factory.createXMLStreamReader(fis);
            
            int personCount = 0;
            while (reader.hasNext()) {
                int event = reader.next();
                if (event == XMLStreamConstants.START_ELEMENT && "person".equals(reader.getLocalName())) {
                    processPerson(reader);
                    personCount++;
                    if (personCount % 10000 == 0) {
                        System.out.println("Read " + personCount + " person elements...");
                    }
                }
            }
        }
    }

    private void processPerson(XMLStreamReader reader) throws XMLStreamException {
        Person p = new Person();
        String idAttr = reader.getAttributeValue(null, "id");
        if (idAttr != null) p.setId(normalize(idAttr));
        
        String nameAttr = reader.getAttributeValue(null, "name");
        if (nameAttr != null) {
            String full = normalize(nameAttr);
            int lastSpace = full.lastIndexOf(' ');
            if (lastSpace != -1) {
                p.setFirstName(full.substring(0, lastSpace).trim());
                p.setLastName(full.substring(lastSpace + 1).trim());
            } else {
                p.setFirstName(full);
            }
        }

        while (reader.hasNext()) {
            int event = reader.next();
            if (event == XMLStreamConstants.START_ELEMENT) {
                String tag = reader.getLocalName();
                String val = getValue(reader);
                if (val == null || val.isEmpty() || "UNKNOWN".equalsIgnoreCase(val) || "NONE".equalsIgnoreCase(val)) continue;
                
                switch (tag) {
                    case "id" -> p.setId(normalize(val));
                    case "firstname" -> p.setFirstName(normalize(val));
                    case "surname", "family", "family-name" -> p.setLastName(normalize(val));
                    case "gender" -> p.setGender(Gender.parse(val));
                    case "fullname" -> processFullName(reader, p);
                    case "wife", "husband", "spouce" -> {
                        if (val.startsWith("P")) p.setSpouseId(val);
                        else p.setSpouseName(val);
                        if ("wife".equals(tag)) p.addGenderHint(Gender.MALE); // spouse is wife -> person is male
                        if ("husband".equals(tag)) p.addGenderHint(Gender.FEMALE); // spouse is husband -> person is female
                    }
                    case "parent", "father", "mother" -> {
                        for (String part : val.split("\\s+")) {
                            if (part.startsWith("P")) p.getParents().add(part);
                            else p.getParentNames().add(val); // Keep full name if not ID
                        }
                    }
                    case "child", "son", "daughter" -> {
                        for (String part : val.split("\\s+")) {
                            if (part.startsWith("P")) p.getChildren().add(part);
                            else p.getChildrenNames().add(val);
                        }
                    }
                    case "siblings", "sibling" -> {
                        for (String part : val.split("\\s+")) {
                            if (part.startsWith("P")) p.getSiblings().add(part);
                            else p.getSiblingNames().add(val);
                        }
                    }
                    case "children-number" -> {
                        try { p.setExpectedChildrenCount(Integer.parseInt(val)); } catch (NumberFormatException ignored) {}
                    }
                    case "siblings-number" -> {
                        try { p.setExpectedSiblingsCount(Integer.parseInt(val)); } catch (NumberFormatException ignored) {}
                    }
                }
            } else if (event == XMLStreamConstants.END_ELEMENT && "person".equals(reader.getLocalName())) {
                break;
            }
        }

        register(p);
    }

    private void processFullName(XMLStreamReader reader, Person p) throws XMLStreamException {
        while (reader.hasNext()) {
            int event = reader.next();
            if (event == XMLStreamConstants.START_ELEMENT) {
                String tag = reader.getLocalName();
                if ("first".equals(tag)) p.setFirstName(normalize(getValue(reader)));
                else if ("family".equals(tag) || "family-name".equals(tag)) p.setLastName(normalize(getValue(reader)));
            } else if (event == XMLStreamConstants.END_ELEMENT && "fullname".equals(reader.getLocalName())) {
                break;
            }
        }
    }

    private void register(Person p) {
        if (p.getId() != null) {
            fragmentsById.computeIfAbsent(p.getId(), k -> new ArrayList<>()).add(p);
        } else {
            String nameKey = getNameKey(p.getFirstName(), p.getLastName());
            if (nameKey != null) {
                fragmentsByName.computeIfAbsent(nameKey, k -> new ArrayList<>()).add(p);
            }
        }
    }

    private String getNameKey(String first, String last) {
        if (first == null && last == null) return null;
        return (normalize(first) + " " + normalize(last)).trim().toLowerCase();
    }

    private String normalize(String s) {
        if (s == null) return "";
        return s.trim().replaceAll("\\s+", " ");
    }

    private String getValue(XMLStreamReader reader) throws XMLStreamException {
        String val = reader.getAttributeValue(null, "value");
        if (val == null) val = reader.getAttributeValue(null, "val");
        if (val == null) val = reader.getAttributeValue(null, "id");
        if (val != null) return val.trim();

        StringBuilder content = new StringBuilder();
        while (reader.hasNext()) {
            int event = reader.next();
            if (event == XMLStreamConstants.CHARACTERS) content.append(reader.getText());
            else if (event == XMLStreamConstants.END_ELEMENT) break;
        }
        return content.toString().trim();
    }
}
