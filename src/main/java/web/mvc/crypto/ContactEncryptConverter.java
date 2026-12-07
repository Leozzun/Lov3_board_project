package web.mvc.crypto;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

// DB 저장 시 암호화, 읽을 때 복호화 (서비스 코드는 평문만 다룸). Spring이 만들어서 ContactCipher를 주입
@Converter
public class ContactEncryptConverter implements AttributeConverter<String, String> {

    private final ContactCipher contactCipher;

    public ContactEncryptConverter(ContactCipher contactCipher) {
        this.contactCipher = contactCipher;
    }

    @Override
    public String convertToDatabaseColumn(String attribute) {
        return contactCipher.encrypt(attribute);
    }

    @Override
    public String convertToEntityAttribute(String dbData) {
        return contactCipher.decrypt(dbData);
    }
}
