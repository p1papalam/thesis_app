package kz.thesis.analysis.application.port;
import kz.thesis.analysis.contract.AnalysisResult;
/** Transaction boundary: inbox dedup -> persist -> incident update -> commit; listener ACK follows. */
public interface HandleAnalysisResultUseCase { void handle(AnalysisResult result); }
