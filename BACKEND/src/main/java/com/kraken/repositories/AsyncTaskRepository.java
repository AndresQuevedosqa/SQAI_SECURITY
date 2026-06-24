package com.kraken.repositories;

import com.kraken.models.AsyncTask;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AsyncTaskRepository extends JpaRepository<AsyncTask, String> {
    Optional<AsyncTask> findById(String id);
}
