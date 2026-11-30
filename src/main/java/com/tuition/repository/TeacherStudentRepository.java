package com.tuition.repository;

import com.tuition.entity.TeacherStudent;
import com.tuition.entity.UserStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TeacherStudentRepository extends JpaRepository<TeacherStudent, Long> {

    Optional<TeacherStudent> findByTeacherIdAndStudentId(Long teacherId, Long studentId);

    List<TeacherStudent> findByTeacherId(Long teacherId);

    List<TeacherStudent> findByTeacherIdAndStatus(Long teacherId, UserStatus status);

    boolean existsByTeacherIdAndStudentIdAndStatus(Long teacherId, Long studentId, UserStatus status);
}
