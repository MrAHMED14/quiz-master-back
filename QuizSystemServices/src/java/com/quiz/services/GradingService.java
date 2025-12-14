package com.quiz.services;

import javax.jws.WebService;
import javax.jws.WebMethod;
import javax.jws.WebParam;
import java.sql.*;
import org.json.JSONArray;
import org.json.JSONObject;

@WebService(serviceName = "GradingService")
public class GradingService {

    private static final String DB_URL = "jdbc:mysql://localhost:3306/quiz_system";
    private static final String DB_USER = "root";
    private static final String DB_PASSWORD = "";

    private Connection getConnection() throws SQLException {
        try {
            Class.forName("com.mysql.jdbc.Driver");
            return DriverManager.getConnection(DB_URL, DB_USER, DB_PASSWORD);
        } catch (ClassNotFoundException e) {
            throw new SQLException("MySQL Driver not found", e);
        }
    }

    @WebMethod(operationName = "gradeQuiz")
    public String gradeQuiz(@WebParam(name = "studentAnswers") String studentAnswers) {

        Connection conn = null;
        PreparedStatement pstmt = null;
        ResultSet rs = null;

        try {
            // Parse the student answers JSON
            // Expected format: {"answers":[{"questionId":2,"selectedChoice":1}, ...]}
            JSONObject answersObj = new JSONObject(studentAnswers);
            JSONArray answers = answersObj.getJSONArray("answers");

            int correctCount = 0;
            int totalQuestions = answers.length();

            conn = getConnection();

            // Query to get correct answer and choices
            String sql = "SELECT q.correct_answer, c.choice_label " +
                    "FROM questions q " +
                    "LEFT JOIN choices c ON q.question_id = c.question_id " +
                    "WHERE q.question_id = ? " +
                    "ORDER BY c.choice_id";
            pstmt = conn.prepareStatement(sql);

            JSONArray results = new JSONArray();

            for (int i = 0; i < answers.length(); i++) {
                JSONObject answer = answers.getJSONObject(i);
                int questionId = answer.getInt("questionId");
                String selectedChoice = answer.getString("selectedChoice").trim().toUpperCase();

                pstmt.setInt(1, questionId);
                rs = pstmt.executeQuery();

                String correctAnswer = null;

                if (rs.next()) {
                    correctAnswer = rs.getString("correct_answer").trim().toUpperCase();
                }

                rs.close();

                // Check if the answer is correct
                boolean isCorrect = false;
                if (correctAnswer != null) {
                    isCorrect = selectedChoice.equals(correctAnswer);
                    if (isCorrect) {
                        correctCount++;
                    }
                }

                // Build result for this question
                JSONObject resultItem = new JSONObject();
                resultItem.put("questionId", questionId);
                resultItem.put("selectedChoice", selectedChoice);
                resultItem.put("correctAnswer", correctAnswer);
                resultItem.put("isCorrect", isCorrect);
                results.put(resultItem);
            }

            // Calculate score percentage
            double scorePercentage = totalQuestions > 0
                    ? ((double) correctCount / totalQuestions) * 100
                    : 0;

            // Build final response
            JSONObject result = new JSONObject();
            result.put("status", "success");
            result.put("score", correctCount);
            result.put("totalQuestions", totalQuestions);
            result.put("percentage", Math.round(scorePercentage * 100.0) / 100.0);
            result.put("correctAnswers", correctCount);
            result.put("incorrectAnswers", totalQuestions - correctCount);
            result.put("results", results);

            return result.toString();

        } catch (Exception e) {
            e.printStackTrace(); // For debugging
            JSONObject error = new JSONObject();
            error.put("status", "error");
            error.put("message", e.getMessage());
            return error.toString();
        } finally {
            try {
                if (rs != null) {
                    rs.close();
                }
                if (pstmt != null) {
                    pstmt.close();
                }
                if (conn != null) {
                    conn.close();
                }
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }
}