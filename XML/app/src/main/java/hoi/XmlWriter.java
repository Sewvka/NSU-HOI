package hoi;

import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Map;

public class XmlWriter {
    public void write(Map<String, Person> registry, String filePath) throws IOException, XMLStreamException {
        XMLOutputFactory factory = XMLOutputFactory.newInstance();
        try (FileOutputStream fos = new FileOutputStream(filePath)) {
            XMLStreamWriter writer = factory.createXMLStreamWriter(fos, "UTF-8");
            writer.writeStartDocument("UTF-8", "1.0");
            writer.writeCharacters("\n");
            writer.writeStartElement("people");
            writer.writeAttribute("count", String.valueOf(registry.size()));
            writer.writeCharacters("\n");

            for (Person p : registry.values()) {
                writePerson(writer, p, registry);
            }

            writer.writeEndElement();
            writer.writeEndDocument();
            writer.flush();
        }
    }

    private void writePerson(XMLStreamWriter writer, Person p, Map<String, Person> registry) throws XMLStreamException {
        writer.writeCharacters("  ");
        writer.writeStartElement("person");
        
        String fullName = (p.getFirstName() != null ? p.getFirstName() : "") + " " + 
                          (p.getLastName() != null ? p.getLastName() : "");
        fullName = fullName.trim();
        if (!fullName.isEmpty()) {
            writer.writeAttribute("name", fullName);
        }
        
        if (p.getId() != null) writer.writeAttribute("id", p.getId());
        writer.writeCharacters("\n");

        if (p.getId() != null) {
            writeCompactElement(writer, "id", "value", p.getId());
        }

        if (p.getGender() != Gender.UNKNOWN) {
            writeSimpleElement(writer, "gender", p.getGender().name());
        }

        writeCompactElement(writer, "children-number", "value", String.valueOf(p.getChildren().size()));
        writeCompactElement(writer, "siblings-number", "value", String.valueOf(p.getSiblings().size()));
        
        if (p.getSpouseId() != null && !isInvalid(p.getSpouseId())) {
            String tag = "spouse";
            Person spouse = registry.get(p.getSpouseId());
            if (spouse != null) {
                if (spouse.getGender() == Gender.MALE) tag = "husband";
                else if (spouse.getGender() == Gender.FEMALE) tag = "wife";
            }
            writeCompactElement(writer, tag, "ref", p.getSpouseId());
        }

        for (String parentId : p.getParents()) {
            if (isInvalid(parentId)) continue;
            String tag = "parent";
            Person parent = registry.get(parentId);
            if (parent != null) {
                if (parent.getGender() == Gender.MALE) tag = "father";
                else if (parent.getGender() == Gender.FEMALE) tag = "mother";
            }
            writeCompactElement(writer, tag, "ref", parentId);
        }

        for (String childId : p.getChildren()) {
            if (isInvalid(childId)) continue;
            String tag = "child";
            Person child = registry.get(childId);
            if (child != null) {
                if (child.getGender() == Gender.MALE) tag = "son";
                else if (child.getGender() == Gender.FEMALE) tag = "daughter";
            }
            writeCompactElement(writer, tag, "ref", childId);
        }

        for (String siblingId : p.getSiblings()) {
            if (isInvalid(siblingId)) continue;
            String tag = "sibling";
            Person sibling = registry.get(siblingId);
            if (sibling != null) {
                if (sibling.getGender() == Gender.MALE) tag = "brother";
                else if (sibling.getGender() == Gender.FEMALE) tag = "sister";
            }
            writeCompactElement(writer, tag, "ref", siblingId);
        }

        writer.writeCharacters("  ");
        writer.writeEndElement();
        writer.writeCharacters("\n");
    }

    private boolean isInvalid(String val) {
        return val == null || val.isEmpty() || "UNKNOWN".equalsIgnoreCase(val) || "NONE".equalsIgnoreCase(val);
    }

    private void writeSimpleElement(XMLStreamWriter writer, String tag, String value) throws XMLStreamException {
        if (!isInvalid(value)) {
            writer.writeCharacters("    ");
            writer.writeStartElement(tag);
            writer.writeCharacters(value);
            writer.writeEndElement();
            writer.writeCharacters("\n");
        }
    }

    private void writeCompactElement(XMLStreamWriter writer, String tag, String attr, String value) throws XMLStreamException {
        if (value != null) {
            writer.writeCharacters("    ");
            writer.writeEmptyElement(tag);
            writer.writeAttribute(attr, value);
            writer.writeCharacters("\n");
        }
    }
}
