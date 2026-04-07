package hoi;

import jakarta.xml.bind.JAXBElement;
import jakarta.xml.bind.annotation.XmlElementDecl;
import jakarta.xml.bind.annotation.XmlRegistry;
import javax.xml.namespace.QName;

@XmlRegistry
public class ObjectFactory {

    @XmlElementDecl(name = "spouse")
    public JAXBElement<Person.Relation> createSpouse(Person.Relation value) {
        return new JAXBElement<>(new QName("spouse"), Person.Relation.class, value);
    }

    @XmlElementDecl(name = "husband")
    public JAXBElement<Person.Relation> createHusband(Person.Relation value) {
        return new JAXBElement<>(new QName("husband"), Person.Relation.class, value);
    }

    @XmlElementDecl(name = "wife")
    public JAXBElement<Person.Relation> createWife(Person.Relation value) {
        return new JAXBElement<>(new QName("wife"), Person.Relation.class, value);
    }

    @XmlElementDecl(name = "parent")
    public JAXBElement<Person.Relation> createParent(Person.Relation value) {
        return new JAXBElement<>(new QName("parent"), Person.Relation.class, value);
    }

    @XmlElementDecl(name = "father")
    public JAXBElement<Person.Relation> createFather(Person.Relation value) {
        return new JAXBElement<>(new QName("father"), Person.Relation.class, value);
    }

    @XmlElementDecl(name = "mother")
    public JAXBElement<Person.Relation> createMother(Person.Relation value) {
        return new JAXBElement<>(new QName("mother"), Person.Relation.class, value);
    }

    @XmlElementDecl(name = "child")
    public JAXBElement<Person.Relation> createChild(Person.Relation value) {
        return new JAXBElement<>(new QName("child"), Person.Relation.class, value);
    }

    @XmlElementDecl(name = "son")
    public JAXBElement<Person.Relation> createSon(Person.Relation value) {
        return new JAXBElement<>(new QName("son"), Person.Relation.class, value);
    }

    @XmlElementDecl(name = "daughter")
    public JAXBElement<Person.Relation> createDaughter(Person.Relation value) {
        return new JAXBElement<>(new QName("daughter"), Person.Relation.class, value);
    }

    @XmlElementDecl(name = "sibling")
    public JAXBElement<Person.Relation> createSibling(Person.Relation value) {
        return new JAXBElement<>(new QName("sibling"), Person.Relation.class, value);
    }

    @XmlElementDecl(name = "brother")
    public JAXBElement<Person.Relation> createBrother(Person.Relation value) {
        return new JAXBElement<>(new QName("brother"), Person.Relation.class, value);
    }

    @XmlElementDecl(name = "sister")
    public JAXBElement<Person.Relation> createSister(Person.Relation value) {
        return new JAXBElement<>(new QName("sister"), Person.Relation.class, value);
    }
}
