package hoi;

import jakarta.xml.bind.annotation.*;
import java.util.ArrayList;
import java.util.List;

@XmlRootElement(name = "people")
@XmlAccessorType(XmlAccessType.FIELD)
public class People {
    @XmlAttribute(name = "count")
    private int count;

    @XmlElement(name = "person")
    private List<Person> persons = new ArrayList<>();

    public People() {}
    public People(List<Person> persons) {
        this.persons = persons;
        this.count = persons.size();
    }

    public List<Person> getPersons() { return persons; }
    public void setPersons(List<Person> persons) { 
        this.persons = persons; 
        this.count = persons.size();
    }
}
