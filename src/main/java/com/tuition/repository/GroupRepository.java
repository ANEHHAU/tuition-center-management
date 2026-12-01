package com.tuition.repository;

import com.tuition.entity.Group;
import com.tuition.entity.GroupStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface GroupRepository extends JpaRepository<Group, Long> {

    Optional<Group> findByPublicToken(String publicToken);

    Optional<Group> findByPublicTokenAndTokenEnabledTrue(String publicToken);

    List<Group> findByCourseId(Long courseId);

    List<Group> findByTeacherId(Long teacherId);

    boolean existsByNameAndCourseId(String name, Long courseId);

    boolean existsByNameAndCourseIdAndStatusNot(String name, Long courseId, GroupStatus status);

    boolean existsByNameAndCourseIdAndStatusNotAndIdNot(String name, Long courseId, GroupStatus status, Long id);

    long countByCourseId(Long courseId);

    @Query("SELECT g.course.id, COUNT(g) FROM Group g WHERE g.course.id IN :courseIds GROUP BY g.course.id")
    List<Object[]> countByCourseIdIn(@Param("courseIds") List<Long> courseIds);
}
