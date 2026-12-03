package kz.thesis.analysis.application.port;
import kz.thesis.analysis.contract.AnalysisResult;
public interface AnalysisEngine { AnalysisResult analyze(AnalysisInputReader.Input input); }
