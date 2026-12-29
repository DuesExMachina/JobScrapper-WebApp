AI service design

What all do we want our AI service to do?
Extract skills, experience, education, projects, certifications, and other relevant information. 
Persist structured metadata rather than the original resume by default.
Match the user metadata gainst scrapped jobs and return back a final result to front end


Start with the AI Service, in this order:
1. Configure Spring Boot, PostgreSQL and JPA.
2. Create the candidate profile and skills entities.
3. Implement an authenticated resume-upload endpoint.
4. Extract PDF/DOCX text and parse it into structured metadata.
5. Save the metadata and expose a profile retrieval API.
6. Implement keyword-based ATS scoring, then add Spring AI for more advanced extraction and semantic matching.