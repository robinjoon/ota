package com.ota.architecture

import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

class ArchitectureTest {

    companion object {
        private val classes = ClassFileImporter()
            .withImportOption(ImportOption.DoNotIncludeTests())
            .importPackages("com.ota")
    }

    @Test
    @DisplayName("domain 패키지는 controller, service, repository, config 패키지에 의존하지 않는다")
    fun domainShouldNotDependOnOtherLayers() {
        noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                "..controller..",
                "..service..",
                "..repository..",
                "..config.."
            )
            .allowEmptyShould(true)
            .because("도메인 계층은 다른 계층에 의존하지 않아야 합니다")
            .check(classes)
    }

    @Test
    @DisplayName("controller 패키지는 repository에 직접 접근하지 않는다")
    fun controllerShouldNotAccessRepository() {
        noClasses()
            .that().resideInAPackage("..controller..")
            .should().dependOnClassesThat().resideInAPackage("..repository..")
            .allowEmptyShould(true)
            .because("컨트롤러는 서비스 계층을 통해서만 데이터에 접근해야 합니다")
            .check(classes)
    }

    @Test
    @DisplayName("@Entity 클래스는 domain 패키지에만 존재한다")
    fun entitiesShouldResideInDomainPackage() {
        classes()
            .that().areAnnotatedWith("jakarta.persistence.Entity")
            .should().resideInAPackage("..domain..")
            .allowEmptyShould(true)
            .because("JPA 엔티티는 도메인 패키지에만 위치해야 합니다")
            .check(classes)
    }

    @Test
    @DisplayName("@RestController 클래스는 controller 패키지에만 존재한다")
    fun restControllersShouldResideInControllerPackage() {
        classes()
            .that().areAnnotatedWith("org.springframework.web.bind.annotation.RestController")
            .should().resideInAPackage("..controller..")
            .allowEmptyShould(true)
            .because("REST 컨트롤러는 controller 패키지에만 위치해야 합니다")
            .check(classes)
    }
}
