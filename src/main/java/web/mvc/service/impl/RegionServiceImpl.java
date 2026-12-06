package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.dto.region.RegionResDto;
import web.mvc.repository.RegionRepository;
import web.mvc.service.RegionService;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RegionServiceImpl implements RegionService {

    private final RegionRepository regionRepository;

    @Override
    public List<RegionResDto> getAllRegions() {
        return regionRepository.findAllByOrderBySortOrderAsc().stream().map(RegionResDto::new).toList();
    }
}
