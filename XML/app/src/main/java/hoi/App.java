package hoi;

import java.util.Map;

public class App {
    public static void main(String[] args) {
        String inputPath = "XML/Sources/people.xml";
        java.io.File file = new java.io.File(inputPath);
        if (!file.exists()) {
            inputPath = "XML/Sources/people_smal.xml";
        }
        if (args.length > 0) {
            inputPath = args[0];
        }
        String outputPath = "XML/output.xml";

        System.out.println("Starting HOI XML Processor (Refined Merge)...");
        long startTime = System.currentTimeMillis();

        try {
            // 1. Parse fragments
            XmlParser parser = new XmlParser();
            System.out.println("Parsing input file: " + inputPath);
            parser.parse(inputPath);
            
            // 2. Enrich & Consolidate (ID-based only)
            System.out.println("Enriching data and resolving relations...");
            DataEnricher enricher = new DataEnricher(parser.getFragmentsById(), parser.getFragmentsByName());
            Map<String, Person> registry = enricher.enrich();
            System.out.println("Final unique persons count (ID-based): " + registry.size());

            // 3. Write
            JaxbWriter writer = new JaxbWriter();
            System.out.println("Writing output to: " + outputPath);
            writer.write(registry, outputPath);

            long endTime = System.currentTimeMillis();
            System.out.println("Processing completed successfully in " + (endTime - startTime) + "ms");
            System.out.println("Result saved to: " + outputPath);

        } catch (Exception e) {
            System.err.println("Error during processing: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }
}
