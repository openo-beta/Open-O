-- admission.admission_notes was only 4 characters, so every note written to it was cut off
-- ("Batch Admit" from a program batch admit, and the CDS import's mark of an imported file).
ALTER TABLE admission MODIFY admission_notes varchar(255) DEFAULT NULL;
