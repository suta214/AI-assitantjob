package com.jobagent.matching;

import com.jobagent.common.Text;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Referentiel de competences techniques avec leurs alias. Sert a extraire les competences d'une offre ou d'un CV
 * et a detecter, dans un texte genere, toute competence non confirmee par la candidate.
 */
public final class SkillVocabulary {
    private static final Map<String, Pattern> SKILLS = new LinkedHashMap<>();

    static {
        add("Java", "java(?!\\s*script)", "java ee", "jakarta ee", "j2ee");
        add("Spring Boot", "spring boot", "springboot", "spring-boot");
        add("Spring", "spring framework", "spring mvc", "spring data", "spring security");
        add("Hibernate", "hibernate");
        add("JPA", "jpa");
        add("Maven", "maven");
        add("Gradle", "gradle");
        add("Kotlin", "kotlin");
        add("Scala", "scala");
        add("Python", "python");
        add("Django", "django");
        add("Flask", "flask");
        add("FastAPI", "fastapi");
        add("JavaScript", "javascript", "ecmascript", "es6");
        add("TypeScript", "typescript");
        add("Node.js", "node\\.?js", "node js");
        add("Express.js", "express\\.?js");
        add("Angular", "angular(?:js)?");
        add("React", "react(?:\\.?js)?", "react native");
        add("Vue.js", "vue(?:\\.?js)?");
        add("Next.js", "next\\.?js");
        add("HTML", "html5?");
        add("CSS", "css3?");
        add("Sass", "sass", "scss");
        add("Tailwind CSS", "tailwind(?: css)?");
        add("Bootstrap", "bootstrap");
        add("PHP", "php");
        add("Laravel", "laravel");
        add("Symfony", "symfony");
        add("C#", "c#", "c sharp");
        add(".NET", "\\.net(?: core)?", "dotnet", "asp\\.net");
        add("C++", "c\\+\\+");
        add("Go", "golang");
        add("Rust", "rust");
        add("Ruby on Rails", "ruby on rails", "rails");
        add("Ruby", "ruby");
        add("Swift", "swift");
        add("Flutter", "flutter");
        add("Dart", "dart");
        add("Android", "android");
        add("iOS", "ios");
        add("SQL", "sql");
        add("PostgreSQL", "postgre(?:s|sql)");
        add("MySQL", "mysql");
        add("MariaDB", "mariadb");
        add("Oracle Database", "oracle db", "oracle database", "pl/sql", "plsql");
        add("SQL Server", "sql server", "mssql", "t-sql");
        add("MongoDB", "mongo(?:db)?");
        add("Redis", "redis");
        add("Elasticsearch", "elastic ?search");
        add("Kafka", "kafka");
        add("RabbitMQ", "rabbitmq");
        add("Docker", "docker");
        add("Kubernetes", "kubernetes", "k8s");
        add("OpenShift", "openshift");
        add("Terraform", "terraform");
        add("Ansible", "ansible");
        add("Jenkins", "jenkins");
        add("GitLab CI", "gitlab ci", "gitlab-ci");
        add("GitHub Actions", "github actions");
        add("CI/CD", "ci/cd", "cicd", "ci cd");
        add("Git", "git");
        add("Linux", "linux", "unix");
        add("Bash", "bash", "shell scripting");
        add("AWS", "aws", "amazon web services");
        add("Azure", "azure");
        add("Google Cloud", "gcp", "google cloud");
        add("Firebase", "firebase");
        add("REST API", "rest api", "restful", "api rest", "rest apis", "apis rest");
        add("GraphQL", "graphql");
        add("gRPC", "grpc");
        add("Microservices", "micro-?services?");
        add("JUnit", "junit");
        add("Mockito", "mockito");
        add("Selenium", "selenium");
        add("Cypress", "cypress");
        add("Playwright", "playwright");
        add("Cucumber", "cucumber", "bdd");
        add("Postman", "postman");
        add("JMeter", "jmeter");
        add("ISTQB", "istqb");
        add("Jira", "jira");
        add("Confluence", "confluence");
        add("Agile", "agile", "agilite");
        add("Scrum", "scrum");
        add("UML", "uml");
        add("Figma", "figma");
        add("Power BI", "power ?bi");
        add("Tableau", "tableau software", "tableau desktop");
        add("Excel", "excel");
        add("Pandas", "pandas");
        add("NumPy", "numpy");
        add("scikit-learn", "scikit-?learn", "sklearn");
        add("TensorFlow", "tensorflow");
        add("PyTorch", "pytorch");
        add("Machine Learning", "machine learning", "apprentissage automatique", "maschinelles lernen");
        add("Deep Learning", "deep learning", "apprentissage profond");
        add("NLP", "nlp", "natural language processing", "traitement automatique du langage");
        add("LLM", "llms?", "large language models?");
        add("LangChain", "langchain");
        add("Apache Spark", "apache spark", "pyspark", "spark");
        add("Hadoop", "hadoop");
        add("Airflow", "airflow");
        add("dbt", "dbt");
        add("ETL", "etl");
        add("SAP", "sap");
        add("Salesforce", "salesforce");
        add("ServiceNow", "servicenow");
        add("ITIL", "itil");
        add("Active Directory", "active directory");
        add("Windows Server", "windows server");
        add("Zendesk", "zendesk");
        add("CRM", "crm");
        add("OAuth", "oauth2?");
        add("Keycloak", "keycloak");
        add("Nginx", "nginx");
        add("Prometheus", "prometheus");
        add("Grafana", "grafana");
        add("SonarQube", "sonarqube", "sonar");
        add("TDD", "tdd", "test driven development");
        add("DevOps", "devops");
        add("n8n", "n8n");
    }

    private SkillVocabulary() {}

    private static void add(String canonical, String... aliases) {
        String alt = String.join("|", aliases);
        SKILLS.put(canonical, Pattern.compile("(?<![a-z0-9+#.])(?:" + alt + ")(?![a-z0-9+#])"));
    }

    /** Competences du referentiel presentes dans le texte, dans l'ordre du referentiel. */
    public static Set<String> find(String text) {
        String folded = Text.fold(text);
        Set<String> found = new LinkedHashSet<>();
        for (var e : SKILLS.entrySet()) {
            if (e.getValue().matcher(folded).find()) found.add(e.getKey());
        }
        // "Spring Boot" implique "Spring" : on evite le double comptage.
        if (found.contains("Spring Boot")) found.remove("Spring");
        if (found.contains("Ruby on Rails")) found.remove("Ruby");
        return found;
    }

    /** Nom canonique d'une competence saisie librement (ou la saisie nettoyee si inconnue du referentiel). */
    public static String canonical(String skill) {
        if (skill == null) return "";
        String folded = Text.fold(skill.trim());
        for (var e : SKILLS.entrySet()) {
            var m = e.getValue().matcher(folded);
            if (m.find() && m.start() == 0 && m.end() == folded.length()) return e.getKey();
        }
        for (var e : SKILLS.entrySet()) {
            if (Text.fold(e.getKey()).equals(folded)) return e.getKey();
        }
        return skill.trim();
    }

    public static boolean isKnown(String canonical) {
        return SKILLS.containsKey(canonical);
    }
}
