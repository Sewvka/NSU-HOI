package hoi;

import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.Marshaller;
import javax.xml.XMLConstants;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Map;

public class JaxbWriter {
    public void write(Map<String, Person> registry, String filePath) throws Exception {
        // Prepare data for JAXB
        for (Person p : registry.values()) {
            p.prepareForMarshalling(registry);
        }
        
        People people = new People(new ArrayList<>(registry.values()));

        JAXBContext context = JAXBContext.newInstance(People.class, Person.class, Person.Relation.class, ObjectFactory.class);
        Marshaller marshaller = context.createMarshaller();
        
        marshaller.setProperty(Marshaller.JAXB_FORMATTED_OUTPUT, Boolean.TRUE);
        marshaller.setProperty(Marshaller.JAXB_ENCODING, "UTF-8");

        // Set Schema for validation
        SchemaFactory sf = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
        Schema schema = sf.newSchema(new File("XML/app/src/main/resources/people.xsd"));
        marshaller.setSchema(schema);

        try (FileOutputStream fos = new FileOutputStream(filePath)) {
            marshaller.marshal(people, fos);
        }
    }
}
