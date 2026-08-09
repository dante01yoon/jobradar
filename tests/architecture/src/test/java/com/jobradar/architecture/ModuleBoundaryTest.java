package com.jobradar.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

class ModuleBoundaryTest {

    private final JavaClasses classes = new ClassFileImporter().importPackages("com.jobradar");

    @Test
    void domainModulesDoNotDependOnInfrastructureOrHttpApi() {
        ArchRule rule = noClasses()
                .that()
                .resideInAnyPackage(
                        "com.jobradar.company..",
                        "com.jobradar.scheduling..",
                        "com.jobradar.collection..",
                        "com.jobradar.posting..",
                        "com.jobradar.outbox..",
                        "com.jobradar.analytics..",
                        "com.jobradar.cache..",
                        "com.jobradar.deadletter..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "com.jobradar.mysql..",
                        "com.jobradar.kafka..",
                        "com.jobradar.api..");

        rule.check(classes);
    }

    @Test
    void apiUsesPortsInsteadOfMysqlAdapterClasses() {
        noClasses()
                .that()
                .resideInAPackage("com.jobradar.api..")
                .should()
                .dependOnClassesThat()
                .resideInAPackage("com.jobradar.mysql..")
                .check(classes);
    }

    @Test
    void jpaEntitiesStayInsideTheMysqlAdapter() {
        classes()
                .that()
                .haveSimpleNameEndingWith("Entity")
                .should()
                .resideInAPackage("com.jobradar.mysql..")
                .check(classes);
    }
}
