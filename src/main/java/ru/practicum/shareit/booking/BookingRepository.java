package ru.practicum.shareit.booking;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {

    @Override
    Optional<Booking> findById(Long id);

    /* ---------- бронирования пользователя как арендатора ---------- */

    @Query("SELECT b FROM Booking b WHERE b.booker.id = :userId ORDER BY b.start DESC")
    List<Booking> findAllByBooker(@Param("userId") Long userId);

    @Query("SELECT b FROM Booking b WHERE b.booker.id = :userId AND b.status = :status ORDER BY b.start DESC")
    List<Booking> findByBookerAndStatus(@Param("userId") Long userId, @Param("status") BookingStatus status);

    @Query("SELECT b FROM Booking b WHERE b.booker.id = :userId AND b.status = :status "
            + "AND b.start <= :now AND b.end > :now ORDER BY b.start DESC")
    List<Booking> findCurrentByBooker(@Param("userId") Long userId,
                                      @Param("status") BookingStatus status,
                                      @Param("now") LocalDateTime now);

    @Query("SELECT b FROM Booking b WHERE b.booker.id = :userId AND b.status = :status "
            + "AND b.end <= :now ORDER BY b.start DESC")
    List<Booking> findPastByBooker(@Param("userId") Long userId,
                                   @Param("status") BookingStatus status,
                                   @Param("now") LocalDateTime now);

    @Query("SELECT b FROM Booking b WHERE b.booker.id = :userId AND b.status = :status "
            + "AND b.start > :now ORDER BY b.start DESC")
    List<Booking> findFutureByBooker(@Param("userId") Long userId,
                                     @Param("status") BookingStatus status,
                                     @Param("now") LocalDateTime now);

    /* ---------- бронирования вещей пользователя как владельца ---------- */

    @Query("SELECT b FROM Booking b WHERE b.item.owner = :ownerId ORDER BY b.start DESC")
    List<Booking> findAllByItemOwner(@Param("ownerId") Long ownerId);

    @Query("SELECT b FROM Booking b WHERE b.item.owner = :ownerId AND b.status = :status ORDER BY b.start DESC")
    List<Booking> findByItemOwnerAndStatus(@Param("ownerId") Long ownerId, @Param("status") BookingStatus status);

    @Query("SELECT b FROM Booking b WHERE b.item.owner = :ownerId AND b.status = :status "
            + "AND b.start <= :now AND b.end > :now ORDER BY b.start DESC")
    List<Booking> findCurrentByItemOwner(@Param("ownerId") Long ownerId,
                                         @Param("status") BookingStatus status,
                                         @Param("now") LocalDateTime now);

    @Query("SELECT b FROM Booking b WHERE b.item.owner = :ownerId AND b.status = :status "
            + "AND b.end <= :now ORDER BY b.start DESC")
    List<Booking> findPastByItemOwner(@Param("ownerId") Long ownerId,
                                      @Param("status") BookingStatus status,
                                      @Param("now") LocalDateTime now);

    @Query("SELECT b FROM Booking b WHERE b.item.owner = :ownerId AND b.status = :status "
            + "AND b.start > :now ORDER BY b.start DESC")
    List<Booking> findFutureByItemOwner(@Param("ownerId") Long ownerId,
                                        @Param("status") BookingStatus status,
                                        @Param("now") LocalDateTime now);

    /* ---------- служебные ---------- */

    /** все бронирования указанных вещей: нужно для lastBooking / nextBooking в выдаче вещей */
    @Query("SELECT b FROM Booking b WHERE b.item.id IN :itemIds")
    List<Booking> findAllByItemIds(@Param("itemIds") Collection<Long> itemIds);

    /** оставлял ли пользователь эту вещь в аренду и завершилась ли она */
    boolean existsByItem_IdAndBooker_IdAndStatusAndEndLessThan(Long itemId,
                                                               Long userId,
                                                               BookingStatus status,
                                                               LocalDateTime now);
}