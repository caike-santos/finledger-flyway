UPDATE ${flyway:defaultSchema}.accounts
    SET
        first_name = COALESCE(
                     first_name,
                     split_part(trim(full_name), ' ', 1)
                     ),
        last_name = COALESCE(
                    last_name,
                    CASE
                        WHEN strpos(trim(full_name), ' ') > 0
                            THEN ltrim(substring(trim(full_name) FROM strpos(trim(full_name), ' ') + 1))
                        ELSE ''
                    END
                    )
WHERE first_name IS NULL
    or last_name IS NULL;