package com.example.restaurant;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.onionArchitecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(
        packages = "com.example.restaurant",
        importOptions = ImportOption.DoNotIncludeTests.class)
class CleanArchTest {

    @ArchTest
    static final ArchRule clean_architecture_layers_are_respected =
            onionArchitecture()
                    .domainModels("..domain.model..")
                    .domainServices("..domain.port..")
                    .applicationServices("..application..")
                    .adapter("persistence", "..infrastructure.persistence..")
                    .adapter("ai", "..infrastructure.ai..")
                    .adapter("maps", "..infrastructure.maps..")
                    .adapter("security", "..infrastructure.security..")
                    .adapter("config", "..infrastructure.config..")
                    .adapter("rest", "..presentation.rest..");

    @ArchTest
    static final ArchRule domain_must_be_pure_java =
            noClasses()
                    .that()
                    .resideInAPackage("..domain..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
                            "org.springframework..",
                            "jakarta.persistence..",
                            "com.fasterxml.jackson..",
                            "tools.jackson..");

    @ArchTest
    static final ArchRule controllers_must_never_access_infrastructure_directly =
            noClasses()
                    .that()
                    .resideInAPackage("..presentation..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
                            "..infrastructure.persistence..",
                            "..infrastructure.ai..",
                            "..infrastructure.maps..");
}
